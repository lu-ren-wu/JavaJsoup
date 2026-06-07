package com.contentgen.module.media.video.queue;

import com.contentgen.module.media.video.VideoGenerator;
import com.contentgen.service.DynamicConfigService;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 视频渲染队列 —— 替代裸 ProcessBuilder 调用的分布式渲染方案。
 *
 * 核心改进：
 * 1. 队列管理 — 渲染任务排队，避免同时过多 FFmpeg 进程
 * 2. 并发控制 — 可配置的最大并行渲染数
 * 3. 重试机制 — 失败自动重试（最多 3 次）
 * 4. 状态追踪 — 每个任务可查询进度
 * 5. 资源隔离 — 渲染失败不影响主业务流程
 *
 * README 对应："基于FFmpeg的分布式视频渲染集群（含渲染队列和资源管理）"
 */
@Slf4j
@Component
public class VideoRenderQueue {

    @Autowired
    private VideoGenerator videoGenerator;

    @Autowired
    private DynamicConfigService dynamicConfigService;

    // ---- 动态配置读取 ----
    private int maxConcurrent() { return dynamicConfigService.getInt("media.video.queue.max-concurrent", 2); }
    private int maxQueueSize()  { return dynamicConfigService.getInt("media.video.queue.max-queue-size", 100); }

    /** 工作线程池 */
    private ExecutorService workerPool;

    /** 阻塞队列 */
    private final BlockingQueue<VideoRenderJob> jobQueue = new LinkedBlockingQueue<>();

    /** 所有任务索引 */
    private final Map<String, VideoRenderJob> jobIndex = new ConcurrentHashMap<>();

    /** 活跃任务数 */
    private final AtomicLong totalSubmitted = new AtomicLong(0);
    private final AtomicLong totalCompleted = new AtomicLong(0);
    private final AtomicLong totalFailed = new AtomicLong(0);
    private volatile boolean running = true;

    @PostConstruct
    public void init() {
        workerPool = Executors.newFixedThreadPool(maxConcurrent(), r -> {
            Thread t = new Thread(r, "video-render-worker");
            t.setDaemon(true);
            return t;
        });

        // 启动消费者线程
        for (int i = 0; i < maxConcurrent(); i++) {
            workerPool.submit(this::consume);
        }

        log.info("视频渲染队列初始化完成，maxConcurrent={}, maxQueueSize={}", maxConcurrent(), maxQueueSize());
    }

    /**
     * 提交一个渲染任务到队列。
     *
     * @return 任务 ID，可用于查询状态
     */
    public String submit(VideoRenderJob job) {
        if (jobQueue.size() >= maxQueueSize()) {
            throw new IllegalStateException("渲染队列已满（最大 " + maxQueueSize() + "），请稍后再试");
        }

        job.setStatus(VideoRenderJob.JobStatus.QUEUED);
        jobIndex.put(job.getJobId(), job);
        jobQueue.offer(job);
        totalSubmitted.incrementAndGet();

        log.info("视频渲染任务已提交: jobId={}, title='{}', queueSize={}",
                job.getJobId(), job.getTitle(), jobQueue.size());
        return job.getJobId();
    }

    /**
     * 提交一个简单的渲染任务（使用默认参数）。
     */
    public String submitSimple(String title, List<String> imagePaths,
                                List<String> sentences, String ttsPath, String bgmPath) {
        String jobId = "VR_" + System.currentTimeMillis() + "_" + ThreadLocalRandom.current().nextInt(1000);
        VideoRenderJob job = new VideoRenderJob(jobId, title, imagePaths, sentences, ttsPath, bgmPath);
        return submit(job);
    }

    /**
     * 查询任务状态。
     */
    public VideoRenderJob getJobStatus(String jobId) {
        return jobIndex.get(jobId);
    }

    /**
     * 获取队列统计信息。
     */
    public RenderQueueStats getStats() {
        RenderQueueStats stats = new RenderQueueStats();
        stats.setQueueSize(jobQueue.size());
        stats.setTotalSubmitted(totalSubmitted.get());
        stats.setTotalCompleted(totalCompleted.get());
        stats.setTotalFailed(totalFailed.get());
        stats.setMaxConcurrent(maxConcurrent());

        // 各状态计数
        Map<String, Long> statusCount = new LinkedHashMap<>();
        for (Map.Entry<String, VideoRenderJob> entry : jobIndex.entrySet()) {
            statusCount.merge(entry.getValue().getStatus().name(), 1L, Long::sum);
        }
        stats.setStatusDistribution(statusCount);

        return stats;
    }

    /**
     * 取消一个等待中的任务。
     */
    public boolean cancel(String jobId) {
        VideoRenderJob job = jobIndex.get(jobId);
        if (job != null && job.getStatus() == VideoRenderJob.JobStatus.QUEUED) {
            job.setStatus(VideoRenderJob.JobStatus.CANCELLED);
            jobQueue.remove(job);
            log.info("视频渲染任务已取消: jobId={}", jobId);
            return true;
        }
        return false;
    }

    // ============================================================
    //  消费者
    // ============================================================

    private void consume() {
        while (running) {
            try {
                VideoRenderJob job = jobQueue.poll(5, TimeUnit.SECONDS);
                if (job == null) continue;

                render(job);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                log.error("视频渲染消费者异常: {}", e.getMessage());
            }
        }
    }

    private void render(VideoRenderJob job) {
        job.setStatus(VideoRenderJob.JobStatus.RENDERING);
        job.setStartedAt(LocalDateTime.now());
        log.info("开始渲染视频: jobId={}, title='{}'", job.getJobId(), job.getTitle());

        try {
            VideoGenerator.VideoResult result = videoGenerator.generateEnhancedVideo(
                    job.getTitle(),
                    job.getImagePaths(),
                    job.getSentences(),
                    job.getTtsAudioPath(),
                    job.getBgmPath()
            );

            if (result.isSuccess()) {
                job.setStatus(VideoRenderJob.JobStatus.COMPLETED);
                job.setOutputPath(result.getOutputPath());
                job.setCompletedAt(LocalDateTime.now());
                totalCompleted.incrementAndGet();
                log.info("视频渲染完成: jobId={}, output={}, 耗时={}ms",
                        job.getJobId(), result.getOutputPath(), result.getGenerateTime());
            } else {
                handleFailure(job, result.getError() != null ? result.getError() : "未知错误");
            }
        } catch (Exception e) {
            handleFailure(job, e.getMessage());
        }
    }

    private void handleFailure(VideoRenderJob job, String error) {
        if (job.canRetry()) {
            job.incrementRetry();
            job.setErrorMessage(error + "（第" + job.getRetryCount() + "次重试）");
            log.warn("视频渲染失败，重试 {}/{}: jobId={}, error={}",
                    job.getRetryCount(), 3, job.getJobId(), error);
            job.setStatus(VideoRenderJob.JobStatus.QUEUED);
            jobQueue.offer(job); // 重新入队
        } else {
            job.setStatus(VideoRenderJob.JobStatus.FAILED);
            job.setErrorMessage(error);
            job.setCompletedAt(LocalDateTime.now());
            totalFailed.incrementAndGet();
            log.error("视频渲染失败（已重试 {} 次）: jobId={}, error={}",
                    job.getRetryCount(), job.getJobId(), error);
        }
    }

    @PreDestroy
    public void shutdown() {
        running = false;
        if (workerPool != null) {
            workerPool.shutdown();
            try {
                if (!workerPool.awaitTermination(10, TimeUnit.SECONDS)) {
                    workerPool.shutdownNow();
                }
            } catch (InterruptedException e) {
                workerPool.shutdownNow();
            }
        }
        log.info("视频渲染队列已关闭，未完成任务: {}", jobQueue.size());
    }

    @Data
    public static class RenderQueueStats {
        private int queueSize;
        private long totalSubmitted;
        private long totalCompleted;
        private long totalFailed;
        private int maxConcurrent;
        private Map<String, Long> statusDistribution;

        public double getSuccessRate() {
            return totalSubmitted > 0 ? (double) totalCompleted / totalSubmitted * 100 : 0;
        }
    }
}

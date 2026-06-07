package com.contentgen.module.media.video.queue;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 视频渲染任务。
 *
 * 封装一次视频生成请求的所有参数和状态。
 * 提交到 VideoRenderQueue 后由工作线程异步处理。
 */
public class VideoRenderJob {

    public enum JobStatus {
        QUEUED,         // 排队中
        RENDERING,      // 渲染中
        COMPLETED,      // 完成
        FAILED,         // 失败
        CANCELLED       // 已取消
    }

    private final String jobId;
    private final String title;
    private final List<String> imagePaths;
    private final List<String> sentences;
    private final String ttsAudioPath;
    private final String bgmPath;

    private JobStatus status;
    private String outputPath;
    private String errorMessage;
    private int retryCount;
    private static final int MAX_RETRIES = 3;
    private final LocalDateTime createdAt;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;

    public VideoRenderJob(String jobId, String title, List<String> imagePaths,
                          List<String> sentences, String ttsAudioPath, String bgmPath) {
        this.jobId = jobId;
        this.title = title;
        this.imagePaths = imagePaths;
        this.sentences = sentences;
        this.ttsAudioPath = ttsAudioPath;
        this.bgmPath = bgmPath;
        this.status = JobStatus.QUEUED;
        this.retryCount = 0;
        this.createdAt = LocalDateTime.now();
    }

    public boolean canRetry() { return retryCount < MAX_RETRIES; }

    public void incrementRetry() { this.retryCount++; }

    // Getters
    public String getJobId() { return jobId; }
    public String getTitle() { return title; }
    public List<String> getImagePaths() { return imagePaths; }
    public List<String> getSentences() { return sentences; }
    public String getTtsAudioPath() { return ttsAudioPath; }
    public String getBgmPath() { return bgmPath; }

    public JobStatus getStatus() { return status; }
    public void setStatus(JobStatus status) { this.status = status; }

    public String getOutputPath() { return outputPath; }
    public void setOutputPath(String outputPath) { this.outputPath = outputPath; }

    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }

    public int getRetryCount() { return retryCount; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime t) { this.startedAt = t; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime t) { this.completedAt = t; }
}

package com.contentgen.module.publish.scheduler;

import com.contentgen.common.mq.MessageProducer;
import com.contentgen.module.publish.adapter.PublishAdapter;
import com.contentgen.module.publish.service.PublishService;
import com.contentgen.service.DynamicConfigService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Component
@Slf4j
public class PublishScheduler {

    @Autowired
    private PublishService publishService;

    @Autowired
    private MessageProducer messageProducer;

    @Autowired
    private DynamicConfigService dynamicConfigService;

    private boolean jitterEnabled() { return dynamicConfigService.getBoolean("publish.scheduler.jitter-enabled", true); }
    private double jitterRange()   { return dynamicConfigService.getDouble("publish.scheduler.jitter-range", 0.30); }

    private final Map<String, ScheduledTask> scheduledTasks = new ConcurrentHashMap<>();
    private ScheduledExecutorService scheduler;
    private final Random random = new Random();

    @PostConstruct
    public void init() {
        scheduler = Executors.newScheduledThreadPool(5);
        log.info("发布调度器初始化完成，随机抖动={}(±{}%), 防检测机制已启用",
                jitterEnabled() ? "已开启" : "已关闭", (int)(jitterRange() * 100));
    }

    public String scheduleTask(String platform, String title, String content, long publishTime, Map<String, Object> params) {
        long delay = publishTime - System.currentTimeMillis();
        if (delay <= 0) {
            log.warn("发布时间已过，立即执行发布");
            delay = 0;
        }

        // 随机抖动：在延迟基础上 ±jitterRange%，避免固定间隔触发平台风控
        if (jitterEnabled() && delay > 60_000) {
            double jitterFactor = 1.0 + (random.nextDouble() * 2 - 1) * jitterRange();
            long originalDelay = delay;
            delay = (long) (delay * jitterFactor);
            // 保证抖动后至少还有 30 秒，且不超过原延迟的 2 倍
            delay = Math.max(delay, 30_000);
            delay = Math.min(delay, originalDelay * 2);
            log.debug("定时任务抖动: delay {}ms → {}ms (factor={})", originalDelay, delay, String.format("%.2f", jitterFactor));
        }

        String taskId = platform + "_" + System.currentTimeMillis();

        ScheduledTask task = new ScheduledTask();
        task.setTaskId(taskId);
        task.setPlatform(platform);
        task.setTitle(title);
        task.setContent(content);
        task.setParams(params);
        task.setPublishTime(publishTime);

        scheduledTasks.put(taskId, task);

        scheduler.schedule(() -> executeTask(task), delay, TimeUnit.MILLISECONDS);

        log.info("定时发布任务已创建: taskId={}, platform={}, publishTime={}",
            taskId, platform, publishTime);

        return taskId;
    }

    private void executeTask(ScheduledTask task) {
        try {
            log.info("执行定时发布任务: taskId={}", task.getTaskId());

            PublishAdapter.PublishResult result = publishService.publishToPlatform(
                task.getPlatform(),
                task.getTitle(),
                task.getContent(),
                task.getParams()
            );

            if (result.isSuccess()) {
                log.info("定时发布成功: taskId={}, articleId={}",
                    task.getTaskId(), result.getArticleId());
            } else {
                log.error("定时发布失败: taskId={}, message={}",
                    task.getTaskId(), result.getMessage());

                messageProducer.sendPublishMessage(
                    task.getTaskId(),
                    task.getPlatform(),
                    task.getPublishTime() + 300000
                );
            }

            scheduledTasks.remove(task.getTaskId());

        } catch (Exception e) {
            log.error("执行定时发布任务异常: taskId={}", task.getTaskId(), e);

            messageProducer.sendPublishMessage(
                task.getTaskId(),
                task.getPlatform(),
                System.currentTimeMillis() + 300000
            );
        }
    }

    public boolean cancelTask(String taskId) {
        ScheduledTask task = scheduledTasks.remove(taskId);
        if (task != null) {
            log.info("取消定时任务: taskId={}", taskId);
            return true;
        }
        return false;
    }

    public Map<String, Object> getTaskStatus(String taskId) {
        ScheduledTask task = scheduledTasks.get(taskId);
        if (task == null) {
            return null;
        }

        Map<String, Object> status = new ConcurrentHashMap<>();
        status.put("taskId", task.getTaskId());
        status.put("platform", task.getPlatform());
        status.put("title", task.getTitle());
        status.put("publishTime", task.getPublishTime());
        status.put("remainingTime", task.getPublishTime() - System.currentTimeMillis());
        status.put("status", task.isExecuted() ? "executed" : "pending");

        return status;
    }

    public Map<String, Object> getAllTasksStatus() {
        Map<String, Object> allStatus = new ConcurrentHashMap<>();
        allStatus.put("total", scheduledTasks.size());
        allStatus.put("tasks", scheduledTasks.keySet());
        return allStatus;
    }

    @Scheduled(fixedRate = 60000)
    public void cleanupCompletedTasks() {
        scheduledTasks.entrySet().removeIf(entry -> entry.getValue().isExecuted());
    }

    public void shutdown() {
        if (scheduler != null) {
            scheduler.shutdown();
            try {
                if (!scheduler.awaitTermination(10, TimeUnit.SECONDS)) {
                    scheduler.shutdownNow();
                }
            } catch (InterruptedException e) {
                scheduler.shutdownNow();
            }
        }
        log.info("发布调度器已关闭");
    }

    @lombok.Data
    private static class ScheduledTask {
        private String taskId;
        private String platform;
        private String title;
        private String content;
        private Map<String, Object> params;
        private long publishTime;
        private boolean executed;

        public boolean isExecuted() {
            return executed;
        }

        public void setExecuted(boolean executed) {
            this.executed = executed;
        }
    }
}
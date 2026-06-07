package com.contentgen.common.task;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

@Component
@Slf4j
public class CustomTaskScheduler {

    private final ExecutorService executorService;
    private final ScheduledExecutorService scheduledExecutorService;
    private final AtomicInteger taskCounter;

    public CustomTaskScheduler() {
        this.executorService = Executors.newFixedThreadPool(10);
        this.scheduledExecutorService = Executors.newScheduledThreadPool(5);
        this.taskCounter = new AtomicInteger(0);
        log.info("任务调度器初始化完成");
    }

    public void submitTask(Runnable task) {
        int taskId = taskCounter.incrementAndGet();
        log.debug("提交任务 #{}", taskId);
        executorService.submit(() -> {
            try {
                task.run();
            } catch (Exception e) {
                log.error("任务 #{} 执行失败", taskId, e);
            }
        });
    }

    public void submitTask(String taskName, Runnable task) {
        log.info("提交命名任务: {}", taskName);
        executorService.submit(() -> {
            try {
                log.info("开始执行任务: {}", taskName);
                task.run();
                log.info("任务完成: {}", taskName);
            } catch (Exception e) {
                log.error("任务 {} 执行失败", taskName, e);
            }
        });
    }

    public void scheduleTask(Runnable task, long delay, TimeUnit unit) {
        scheduledExecutorService.schedule(task, delay, unit);
        log.debug("调度延迟任务，延迟 {} {}", delay, unit);
    }

    public void scheduleAtFixedRate(Runnable task, long initialDelay, long period, TimeUnit unit) {
        scheduledExecutorService.scheduleAtFixedRate(task, initialDelay, period, unit);
        log.debug("调度固定频率任务，初始延迟 {}，周期 {} {}", initialDelay, period, unit);
    }

    public void shutdown() {
        log.info("关闭任务调度器...");
        executorService.shutdown();
        scheduledExecutorService.shutdown();
        try {
            if (!executorService.awaitTermination(10, TimeUnit.SECONDS)) {
                executorService.shutdownNow();
            }
            if (!scheduledExecutorService.awaitTermination(10, TimeUnit.SECONDS)) {
                scheduledExecutorService.shutdownNow();
            }
        } catch (InterruptedException e) {
            executorService.shutdownNow();
            scheduledExecutorService.shutdownNow();
        }
        log.info("任务调度器已关闭");
    }
}
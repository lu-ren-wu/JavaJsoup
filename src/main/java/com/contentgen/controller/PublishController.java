package com.contentgen.controller;

import com.contentgen.common.result.Result;
import com.contentgen.module.publish.adapter.PublishAdapter;
import com.contentgen.module.publish.scheduler.PublishScheduler;
import com.contentgen.module.publish.service.PublishService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/publish")
@Slf4j
public class PublishController {

    @Autowired
    private PublishService publishService;

    @Autowired
    private PublishScheduler publishScheduler;

    @PostMapping("/content")
    public Result<PublishAdapter.PublishResult> publishContent(
            @RequestParam String platform,
            @RequestParam String title,
            @RequestParam String content) {
        log.info("发布内容请求: platform={}, title={}", platform, title);
        PublishAdapter.PublishResult result =
                publishService.publishToPlatform(platform, title, content, null);
        return result.isSuccess()
                ? Result.success(result, "发布成功")
                : Result.error(result.getMessage());
    }

    @PostMapping("/content/multi")
    public Result<List<PublishAdapter.PublishResult>> publishToMultiPlatform(
            @RequestBody Map<String, Object> request) {
        @SuppressWarnings("unchecked")
        List<String> platforms = (List<String>) request.get("platforms");
        String title = (String) request.get("title");
        String content = (String) request.get("content");
        log.info("批量发布请求: platforms={}, title={}", platforms, title);
        return Result.success(
                publishService.publishToMultiPlatform(platforms, title, content, null),
                "发布完成");
    }

    @PostMapping("/schedule")
    public Result<PublishService.ScheduleResult> schedulePublish(
            @RequestBody Map<String, Object> request) {
        String platform = (String) request.get("platform");
        String title = (String) request.get("title");
        String content = (String) request.get("content");
        Long publishTime = ((Number) request.get("publishTime")).longValue();
        log.info("定时发布请求: platform={}, title={}, publishTime={}",
                platform, title, publishTime);
        return Result.success(
                publishService.schedulePublish(platform, title, content, publishTime, null),
                "定时任务创建成功");
    }

    @GetMapping("/schedule/{taskId}")
    public Result<Map<String, Object>> getScheduleStatus(@PathVariable String taskId) {
        Map<String, Object> status = publishScheduler.getTaskStatus(taskId);
        return status != null
            ? Result.success(status, "获取成功")
            : Result.error("任务不存在");
    }

    @DeleteMapping("/schedule/{taskId}")
    public Result<String> cancelSchedule(@PathVariable String taskId) {
        boolean cancelled = publishScheduler.cancelTask(taskId);
        return cancelled
            ? Result.success("取消成功")
            : Result.error("取消失败，任务可能已执行或不存在");
    }

    @GetMapping("/platforms")
    public Result<List<String>> getPlatforms() {
        return Result.success(publishService.getSupportedPlatforms(), "获取成功");
    }

    @GetMapping("/platforms/validate")
    public Result<Map<String, Boolean>> validatePlatforms() {
        return Result.success(publishService.validateAllPlatforms(), "验证完成");
    }
}

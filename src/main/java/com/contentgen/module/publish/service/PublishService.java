package com.contentgen.module.publish.service;

import com.contentgen.module.publish.adapter.PublishAdapter;
import com.contentgen.service.DynamicConfigService;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Slf4j
public class PublishService {

    @Autowired
    private List<PublishAdapter> adapters;

    @Autowired(required = false)
    private PythonPublishRunner pythonPublishRunner;

    @Autowired
    private DynamicConfigService dynamicConfigService;

    private boolean pythonPublishEnabled() {
        return dynamicConfigService.getBoolean("publish.python.enabled", false);
    }

    private final Map<String, PublishAdapter> adapterMap = new ConcurrentHashMap<>();

    @PostConstruct
    public void init() {
        if (adapters != null) {
            for (PublishAdapter adapter : adapters) {
                adapterMap.put(adapter.getPlatformName(), adapter);
                log.info("注册发布适配器: {}", adapter.getPlatformName());
            }
        }
        if (pythonPublishEnabled() && pythonPublishRunner != null) {
            log.info("Python发布脚本已启用 (publish.python.enabled=true)");
        } else {
            log.info("Python发布脚本未启用，使用Java模拟发布");
        }
        log.info("发布服务初始化完成，共 {} 个适配器", adapterMap.size());
    }

    public PublishAdapter.PublishResult publishToPlatform(String platform, String title, String content, Map<String, Object> params) {
        // Python 自动化发布模式（优先）
        if (pythonPublishEnabled() && pythonPublishRunner != null
                && pythonPublishRunner.isPythonAvailable()) {
            log.info("使用Python脚本发布到 {}: {}", platform, title);
            return pythonPublishRunner.runPublish(platform, title, content, params);
        }

        // Java 适配器模式（降级）
        PublishAdapter adapter = adapterMap.get(platform);
        if (adapter == null) {
            log.error("未找到平台 {} 对应的发布适配器", platform);
            PublishAdapter.PublishResult result = new PublishAdapter.PublishResult();
            result.setSuccess(false);
            result.setMessage("不支持的平台: " + platform);
            return result;
        }

        log.info("使用适配器 {} 发布内容到 {}", adapter.getClass().getSimpleName(), platform);
        return adapter.publish(title, content, params);
    }

    public List<PublishAdapter.PublishResult> publishToMultiPlatform(List<String> platforms, String title, String content, Map<String, Object> params) {
        List<PublishAdapter.PublishResult> results = new java.util.ArrayList<>();

        for (String platform : platforms) {
            try {
                PublishAdapter.PublishResult result = publishToPlatform(platform, title, content, params);
                results.add(result);
            } catch (Exception e) {
                log.error("发布到 {} 失败: {}", platform, e.getMessage());
                PublishAdapter.PublishResult result = new PublishAdapter.PublishResult();
                result.setPlatform(platform);
                result.setSuccess(false);
                result.setMessage(e.getMessage());
                results.add(result);
            }
        }

        return results;
    }

    public List<PublishAdapter.PublishResult> publishToAll(String title, String content, Map<String, Object> params) {
        return publishToMultiPlatform(new java.util.ArrayList<>(adapterMap.keySet()), title, content, params);
    }

    public ScheduleResult schedulePublish(String platform, String title, String content, long publishTime, Map<String, Object> params) {
        PublishAdapter adapter = adapterMap.get(platform);
        if (adapter == null) {
            ScheduleResult result = new ScheduleResult();
            result.setSuccess(false);
            result.setMessage("不支持的平台: " + platform);
            return result;
        }

        try {
            adapter.schedule(title, content, publishTime, params);
            ScheduleResult scheduleResult = new ScheduleResult();
            scheduleResult.setSuccess(true);
            scheduleResult.setPlatform(platform);
            scheduleResult.setScheduledTime(publishTime);
            scheduleResult.setMessage("定时发布任务创建成功");
            return scheduleResult;
        } catch (Exception e) {
            ScheduleResult result = new ScheduleResult();
            result.setSuccess(false);
            result.setMessage("创建定时任务失败: " + e.getMessage());
            return result;
        }
    }

    public List<String> getSupportedPlatforms() {
        return new java.util.ArrayList<>(adapterMap.keySet());
    }

    public boolean validatePlatform(String platform) {
        PublishAdapter adapter = adapterMap.get(platform);
        return adapter != null && adapter.validate();
    }

    public Map<String, Boolean> validateAllPlatforms() {
        Map<String, Boolean> validation = new ConcurrentHashMap<>();
        adapterMap.forEach((platform, adapter) -> {
            validation.put(platform, adapter.validate());
        });
        return validation;
    }

    @Data
    public static class ScheduleResult {
        private boolean success;
        private String platform;
        private long scheduledTime;
        private String message;
        private String taskId;
    }
}
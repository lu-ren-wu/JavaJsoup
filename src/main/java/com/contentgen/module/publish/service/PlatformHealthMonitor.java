package com.contentgen.module.publish.service;

import com.contentgen.module.publish.adapter.PublishAdapter;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 平台健康监控器。
 *
 * 定时检查各发布适配器的健康状态，异常时自动标记暂停。
 * 每天零点重置发布计数。
 */
@Slf4j
@Component
public class PlatformHealthMonitor {

    @Autowired
    private List<PublishAdapter> adapters;

    private final Map<String, PlatformStatus> statusMap = new ConcurrentHashMap<>();

    @PostConstruct
    public void init() {
        for (PublishAdapter adapter : adapters) {
            PlatformStatus status = new PlatformStatus();
            status.platform = adapter.getPlatformName();
            status.healthy = true;
            status.maxDaily = adapter.getMaxDailyPublish();
            status.minInterval = adapter.getMinIntervalSeconds();
            statusMap.put(adapter.getPlatformName(), status);
        }
        log.info("平台健康监控器初始化完成，监控 {} 个平台", adapters.size());
    }

    /**
     * 获取所有平台状态。
     */
    public List<PlatformStatus> getAllStatus() {
        List<PlatformStatus> result = new ArrayList<>();
        for (PublishAdapter adapter : adapters) {
            PlatformStatus status = statusMap.get(adapter.getPlatformName());
            if (status != null) {
                status.healthy = adapter.isHealthy();
                status.dailyPublishCount = adapter.getDailyPublishCount().get();
                status.lastErrorTime = adapter.getLastErrorTime();
                status.lastErrorReason = adapter.getLastErrorReason();
                status.canPublish = adapter.canPublish();
                result.add(status);
            }
        }
        return result;
    }

    /**
     * 获取异常平台列表。
     */
    public List<PlatformStatus> getUnhealthyPlatforms() {
        List<PlatformStatus> unhealthy = new ArrayList<>();
        for (PlatformStatus status : getAllStatus()) {
            if (!status.healthy) {
                unhealthy.add(status);
            }
        }
        return unhealthy;
    }

    /**
     * 尝试恢复所有异常平台。
     */
    public void recoverAll() {
        for (PublishAdapter adapter : adapters) {
            if (!adapter.isHealthy()) {
                // 检查是否已过冷却期（异常后至少等待1小时再尝试）
                if (adapter.getLastErrorTime() > 0
                        && System.currentTimeMillis() - adapter.getLastErrorTime() > 3600_000) {
                    adapter.markHealthy();
                    log.info("平台 {} 已过冷却期，标记为恢复", adapter.getPlatformName());
                }
            }
        }
    }

    /**
     * 定时检查：每 30 分钟检查一次异常平台。
     */
    @Scheduled(fixedRate = 30 * 60 * 1000)
    public void scheduledHealthCheck() {
        List<PlatformStatus> unhealthy = getUnhealthyPlatforms();
        if (!unhealthy.isEmpty()) {
            log.warn("健康检查: {} 个平台异常: {}", unhealthy.size(),
                    unhealthy.stream().map(s -> s.platform).collect(java.util.stream.Collectors.toList()));
            recoverAll();
        }
    }

    /**
     * 每天零点重置发布计数。
     */
    @Scheduled(cron = "0 0 0 * * ?")
    public void resetDailyCounts() {
        log.info("重置所有平台每日发布计数");
        for (PublishAdapter adapter : adapters) {
            adapter.resetDailyCount();
        }
    }

    @Data
    public static class PlatformStatus {
        private String platform;
        private boolean healthy;
        private int maxDaily;
        private int minInterval;
        private int dailyPublishCount;
        private long lastErrorTime;
        private String lastErrorReason;
        private boolean canPublish;
        private LocalDateTime checkTime = LocalDateTime.now();
    }
}

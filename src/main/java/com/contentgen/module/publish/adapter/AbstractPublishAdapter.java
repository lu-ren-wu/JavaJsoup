package com.contentgen.module.publish.adapter;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * 发布适配器抽象基类。
 *
 * 提供频率控制和健康检测的默认实现，
 * 子类只需关注具体的发布逻辑。
 */
public abstract class AbstractPublishAdapter implements PublishAdapter {

    private final AtomicInteger dailyPublishCount = new AtomicInteger(0);
    private volatile boolean healthy = true;
    private volatile long lastErrorTime = 0;
    private volatile String lastErrorReason = "";

    // ============================================================
    //  频率控制
    // ============================================================

    @Override
    public AtomicInteger getDailyPublishCount() {
        return dailyPublishCount;
    }

    @Override
    public void resetDailyCount() {
        dailyPublishCount.set(0);
    }

    @Override
    public void recordPublish() {
        dailyPublishCount.incrementAndGet();
    }

    @Override
    public boolean canPublish() {
        return dailyPublishCount.get() < getMaxDailyPublish();
    }

    // ============================================================
    //  健康检测
    // ============================================================

    @Override
    public boolean isHealthy() {
        return healthy;
    }

    @Override
    public void markUnhealthy(String reason) {
        this.healthy = false;
        this.lastErrorTime = System.currentTimeMillis();
        this.lastErrorReason = reason;
    }

    @Override
    public void markHealthy() {
        this.healthy = true;
        this.lastErrorTime = 0;
        this.lastErrorReason = "";
    }

    @Override
    public long getLastErrorTime() {
        return lastErrorTime;
    }

    @Override
    public String getLastErrorReason() {
        return lastErrorReason;
    }
}

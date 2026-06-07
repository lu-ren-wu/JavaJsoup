package com.contentgen.module.publish.adapter;

import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 发布适配器接口。
 *
 * 每个平台一个实现。专注核心平台（微信、知乎、头条），
 * 内置频率控制和健康检测。
 */
public interface PublishAdapter {

    String getPlatformName();

    PublishResult publish(String title, String content, Map<String, Object> params);

    boolean validate();

    // ============================================================
    //  频率控制
    // ============================================================

    /** 该平台每日最大发布量 */
    int getMaxDailyPublish();

    /** 每次发布之间的最小间隔(秒) */
    int getMinIntervalSeconds();

    /** 今日已发布次数 */
    AtomicInteger getDailyPublishCount();

    /** 检查当前是否可以发布（未超限） */
    default boolean canPublish() {
        return getDailyPublishCount().get() < getMaxDailyPublish();
    }

    /** 记录一次发布（增加计数） */
    default void recordPublish() {
        getDailyPublishCount().incrementAndGet();
    }

    /** 重置每日计数（每天零点由调度器调用） */
    default void resetDailyCount() {
        getDailyPublishCount().set(0);
    }

    // ============================================================
    //  健康检测
    // ============================================================

    /** 该平台是否处于健康状态（有异常时自动标记） */
    boolean isHealthy();

    /** 标记平台异常 */
    void markUnhealthy(String reason);

    /** 标记平台恢复 */
    void markHealthy();

    /** 获取上次异常时间 */
    long getLastErrorTime();

    /** 获取上次异常原因 */
    String getLastErrorReason();

    // ============================================================
    //  默认调度
    // ============================================================

    default PublishResult schedule(String title, String content, long publishTime, Map<String, Object> params) {
        PublishResult result = new PublishResult();
        result.setPlatform(getPlatformName());
        result.setSuccess(true);
        result.setMessage("定时任务已创建，计划发布时间: " + publishTime);
        result.setScheduledTime(publishTime);
        return result;
    }

    class PublishResult {
        private String platform;
        private boolean success;
        private String message;
        private String articleId;
        private String articleUrl;
        private long scheduledTime;
        private long publishTime;

        public String getPlatform() {
            return platform;
        }

        public void setPlatform(String platform) {
            this.platform = platform;
        }

        public boolean isSuccess() {
            return success;
        }

        public void setSuccess(boolean success) {
            this.success = success;
        }

        public String getMessage() {
            return message;
        }

        public void setMessage(String message) {
            this.message = message;
        }

        public String getArticleId() {
            return articleId;
        }

        public void setArticleId(String articleId) {
            this.articleId = articleId;
        }

        public String getArticleUrl() {
            return articleUrl;
        }

        public void setArticleUrl(String articleUrl) {
            this.articleUrl = articleUrl;
        }

        public long getScheduledTime() {
            return scheduledTime;
        }

        public void setScheduledTime(long scheduledTime) {
            this.scheduledTime = scheduledTime;
        }

        public long getPublishTime() {
            return publishTime;
        }

        public void setPublishTime(long publishTime) {
            this.publishTime = publishTime;
        }
    }
}
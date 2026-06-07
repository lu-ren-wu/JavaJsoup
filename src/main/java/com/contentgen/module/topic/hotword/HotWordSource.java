package com.contentgen.module.topic.hotword;

import java.util.List;

/**
 * 行业热词数据源接口。
 *
 * 对接第三方数据服务（新榜、百度指数、搜狗指数等），
 * 获取合法授权的热搜词/趋势数据，替代自建爬虫。
 *
 * 每次数据获取都有明确的 API 调用记录和费用，合规且可持续。
 */
public interface HotWordSource {

    /** 数据源名称（用于显示和配置） */
    String getSourceName();

    /** 获取热词列表 */
    List<HotWord> fetchHotWords(int count);

    /** 是否可用（API Key/配额是否有效） */
    boolean isAvailable();

    /** 推荐刷新间隔（毫秒），避免超频调用浪费配额 */
    long getRecommendedRefreshIntervalMs();

    /** 获取该源的调用统计 */
    SourceStats getStats();

    class HotWord {
        private String word;
        private int heatScore;
        private String category;
        private String source;
        private String trend;     // up / down / new
        private String url;

        public String getWord() { return word; }
        public void setWord(String word) { this.word = word; }
        public int getHeatScore() { return heatScore; }
        public void setHeatScore(int heatScore) { this.heatScore = heatScore; }
        public String getCategory() { return category; }
        public void setCategory(String category) { this.category = category; }
        public String getSource() { return source; }
        public void setSource(String source) { this.source = source; }
        public String getTrend() { return trend; }
        public void setTrend(String trend) { this.trend = trend; }
        public String getUrl() { return url; }
        public void setUrl(String url) { this.url = url; }
    }

    class SourceStats {
        private String sourceName;
        private boolean available;
        private long lastFetchTime;
        private long totalFetches;
        private long totalWordsFetched;
        private long quotaUsed;
        private long quotaLimit;

        public String getSourceName() { return sourceName; }
        public void setSourceName(String sourceName) { this.sourceName = sourceName; }
        public boolean isAvailable() { return available; }
        public void setAvailable(boolean available) { this.available = available; }
        public long getLastFetchTime() { return lastFetchTime; }
        public void setLastFetchTime(long lastFetchTime) { this.lastFetchTime = lastFetchTime; }
        public long getTotalFetches() { return totalFetches; }
        public void setTotalFetches(long totalFetches) { this.totalFetches = totalFetches; }
        public long getTotalWordsFetched() { return totalWordsFetched; }
        public void setTotalWordsFetched(long totalWordsFetched) { this.totalWordsFetched = totalWordsFetched; }
        public long getQuotaUsed() { return quotaUsed; }
        public void setQuotaUsed(long quotaUsed) { this.quotaUsed = quotaUsed; }
        public long getQuotaLimit() { return quotaLimit; }
        public void setQuotaLimit(long quotaLimit) { this.quotaLimit = quotaLimit; }
    }
}

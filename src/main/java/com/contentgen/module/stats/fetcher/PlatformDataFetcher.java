package com.contentgen.module.stats.fetcher;

import com.contentgen.entity.Content;
import com.contentgen.entity.PublishRecord;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 平台数据拉取接口。
 *
 * 对应 README：
 * "通过Java多线程异步拉取各平台后台的阅读、点赞、粉丝增长及收益数据
 * （如百家号分成、抖音佣金），统一写入MySQL"
 *
 * 每个平台实现一个 Fetcher，从各自平台的开放 API 中拉取
 * 文章的阅读、点赞、评论、收益等数据。
 */
public interface PlatformDataFetcher {

    /**
     * 获取对应的平台名称（与 PublishAdapter 中的平台名一致）。
     */
    String getPlatformName();

    /**
     * 拉取指定时间段内的发布记录及统计数据。
     *
     * @param accessToken 平台授权凭证
     * @param startTime   起始时间
     * @param endTime     结束时间
     * @return 拉取到的发布记录列表
     */
    List<FetchedArticle> fetchArticles(String accessToken, LocalDateTime startTime, LocalDateTime endTime);

    /**
     * 根据文章 ID 拉取单篇文章的详细统计数据。
     *
     * @param accessToken 平台授权凭证
     * @param articleId   文章 ID
     * @return 文章的统计数据
     */
    ArticleStats fetchArticleStats(String accessToken, String articleId);

    /**
     * 拉取平台的总体收益数据。
     *
     * @param accessToken 平台授权凭证
     * @return 收益数据
     */
    RevenueData fetchRevenue(String accessToken);

    /**
     * 验证配置的 accessToken 是否有效。
     */
    boolean validateAccessToken(String accessToken);

    /**
     * 获取该平台的拉取频率建议（毫秒）。
     * 用于控制调用频率，避免触发风控。
     */
    long getRecommendedFetchIntervalMs();

    /**
     * 是否支持该平台（根据 accessToken / cookie 判断）。
     */
    boolean supports(String platformName);

    /** 拉取的文章数据 */
    class FetchedArticle {
        private String articleId;
        private String title;
        private String url;
        private LocalDateTime publishTime;
        private ArticleStats stats;

        public String getArticleId() { return articleId; }
        public void setArticleId(String articleId) { this.articleId = articleId; }
        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        public String getUrl() { return url; }
        public void setUrl(String url) { this.url = url; }
        public LocalDateTime getPublishTime() { return publishTime; }
        public void setPublishTime(LocalDateTime publishTime) { this.publishTime = publishTime; }
        public ArticleStats getStats() { return stats; }
        public void setStats(ArticleStats stats) { this.stats = stats; }
    }

    /** 文章统计数据 */
    class ArticleStats {
        private long viewCount;
        private long likeCount;
        private long commentCount;
        private long forwardCount;
        private double rewardAmount;
        private long followerGain;
        private LocalDateTime fetchTime;

        public long getViewCount() { return viewCount; }
        public void setViewCount(long viewCount) { this.viewCount = viewCount; }
        public long getLikeCount() { return likeCount; }
        public void setLikeCount(long likeCount) { this.likeCount = likeCount; }
        public long getCommentCount() { return commentCount; }
        public void setCommentCount(long commentCount) { this.commentCount = commentCount; }
        public long getForwardCount() { return forwardCount; }
        public void setForwardCount(long forwardCount) { this.forwardCount = forwardCount; }
        public double getRewardAmount() { return rewardAmount; }
        public void setRewardAmount(double rewardAmount) { this.rewardAmount = rewardAmount; }
        public long getFollowerGain() { return followerGain; }
        public void setFollowerGain(long followerGain) { this.followerGain = followerGain; }
        public LocalDateTime getFetchTime() { return fetchTime; }
        public void setFetchTime(LocalDateTime fetchTime) { this.fetchTime = fetchTime; }
    }

    /** 收益数据 */
    class RevenueData {
        private String platform;
        private double totalRevenue;
        private double todayRevenue;
        private double thisMonthRevenue;
        private Map<String, Double> articleRevenue;
        private LocalDateTime fetchTime;

        public String getPlatform() { return platform; }
        public void setPlatform(String platform) { this.platform = platform; }
        public double getTotalRevenue() { return totalRevenue; }
        public void setTotalRevenue(double totalRevenue) { this.totalRevenue = totalRevenue; }
        public double getTodayRevenue() { return todayRevenue; }
        public void setTodayRevenue(double todayRevenue) { this.todayRevenue = todayRevenue; }
        public double getThisMonthRevenue() { return thisMonthRevenue; }
        public void setThisMonthRevenue(double thisMonthRevenue) { this.thisMonthRevenue = thisMonthRevenue; }
        public Map<String, Double> getArticleRevenue() { return articleRevenue; }
        public void setArticleRevenue(Map<String, Double> articleRevenue) { this.articleRevenue = articleRevenue; }
        public LocalDateTime getFetchTime() { return fetchTime; }
        public void setFetchTime(LocalDateTime fetchTime) { this.fetchTime = fetchTime; }
    }
}

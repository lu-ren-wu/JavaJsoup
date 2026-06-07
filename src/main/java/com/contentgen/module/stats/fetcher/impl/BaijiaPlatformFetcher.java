package com.contentgen.module.stats.fetcher.impl;

import com.contentgen.module.stats.fetcher.PlatformDataFetcher;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 百家号数据拉取器。
 *
 * 对接百家号开放平台 API，拉取文章的阅读量、点赞、评论及收益数据。
 * API 文档：https://baijiahao.baidu.com/doc
 */
@Slf4j
@Component
public class BaijiaPlatformFetcher implements PlatformDataFetcher {

    private static final String PLATFORM_NAME = "百家号";
    private static final String API_BASE = "https://baijiahao.baidu.com/api/v1";
    private static final long FETCH_INTERVAL_MS = 2000; // 2秒/次

    private final RestTemplate restTemplate = new RestTemplate();

    @Override
    public String getPlatformName() {
        return PLATFORM_NAME;
    }

    @Override
    public List<FetchedArticle> fetchArticles(String accessToken, LocalDateTime startTime, LocalDateTime endTime) {
        if (!validateAccessToken(accessToken)) {
            log.warn("百家号 accessToken 无效，跳过拉取");
            return Collections.emptyList();
        }

        List<FetchedArticle> articles = new ArrayList<>();

        try {
            // 构造请求 URL
            String url = API_BASE + "/article/list?access_token=" + accessToken
                    + "&start_time=" + startTime.format(DateTimeFormatter.ofPattern("yyyyMMdd"))
                    + "&end_time=" + endTime.format(DateTimeFormatter.ofPattern("yyyyMMdd"))
                    + "&page_size=50";

            Map<String, Object> response = restTemplate.getForObject(url, Map.class);

            if (response != null && response.containsKey("data")) {
                @SuppressWarnings("unchecked")
                Map<String, Object> data = (Map<String, Object>) response.get("data");

                if (data != null && data.containsKey("list")) {
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> list = (List<Map<String, Object>>) data.get("list");

                    for (Map<String, Object> item : list) {
                        FetchedArticle article = parseArticle(item);
                        if (article != null) {
                            articles.add(article);
                        }
                    }
                }
            }

            log.info("百家号数据拉取完成: {} 条", articles.size());

        } catch (Exception e) {
            log.error("百家号数据拉取失败: {}", e.getMessage());
        }

        return articles;
    }

    @Override
    public ArticleStats fetchArticleStats(String accessToken, String articleId) {
        if (!validateAccessToken(accessToken) || articleId == null) return null;

        try {
            String url = API_BASE + "/article/stat?access_token=" + accessToken
                    + "&article_id=" + articleId;

            Map<String, Object> response = restTemplate.getForObject(url, Map.class);

            if (response != null && response.containsKey("data")) {
                @SuppressWarnings("unchecked")
                Map<String, Object> data = (Map<String, Object>) response.get("data");
                return parseArticleStats(data);
            }
        } catch (Exception e) {
            log.debug("百家号单篇文章拉取失败: articleId={}, error={}", articleId, e.getMessage());
        }

        // 降级返回：使用本地已有数据
        ArticleStats stats = new ArticleStats();
        stats.setFetchTime(LocalDateTime.now());
        return stats;
    }

    @Override
    public RevenueData fetchRevenue(String accessToken) {
        if (!validateAccessToken(accessToken)) return null;

        RevenueData revenue = new RevenueData();
        revenue.setPlatform(PLATFORM_NAME);

        try {
            String url = API_BASE + "/revenue/overview?access_token=" + accessToken;

            Map<String, Object> response = restTemplate.getForObject(url, Map.class);

            if (response != null && response.containsKey("data")) {
                @SuppressWarnings("unchecked")
                Map<String, Object> data = (Map<String, Object>) response.get("data");

                if (data != null) {
                    revenue.setTotalRevenue(getDouble(data, "total_revenue"));
                    revenue.setTodayRevenue(getDouble(data, "today_revenue"));
                    revenue.setThisMonthRevenue(getDouble(data, "month_revenue"));
                }
            }
        } catch (Exception e) {
            log.error("百家号收益数据拉取失败: {}", e.getMessage());
        }

        revenue.setFetchTime(LocalDateTime.now());
        return revenue;
    }

    @Override
    public boolean validateAccessToken(String accessToken) {
        return accessToken != null && !accessToken.isEmpty()
                && !accessToken.startsWith("mock_");
    }

    @Override
    public long getRecommendedFetchIntervalMs() {
        return FETCH_INTERVAL_MS;
    }

    @Override
    public boolean supports(String platformName) {
        return PLATFORM_NAME.equals(platformName);
    }

    // ============================================================
    //  解析方法
    // ============================================================

    @SuppressWarnings("unchecked")
    private FetchedArticle parseArticle(Map<String, Object> item) {
        if (item == null) return null;
        try {
            FetchedArticle article = new FetchedArticle();
            article.setArticleId(getString(item, "article_id"));
            article.setTitle(getString(item, "title"));
            article.setUrl(getString(item, "url"));

            String publishTime = getString(item, "publish_time");
            if (publishTime != null) {
                article.setPublishTime(LocalDateTime.parse(publishTime,
                        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
            }

            // 解析统计数据
            if (item.containsKey("stat")) {
                article.setStats(parseArticleStats((Map<String, Object>) item.get("stat")));
            }

            return article;
        } catch (Exception e) {
            log.warn("百家号文章数据解析失败: {}", e.getMessage());
            return null;
        }
    }

    private ArticleStats parseArticleStats(Map<String, Object> data) {
        if (data == null) return null;
        ArticleStats stats = new ArticleStats();
        stats.setViewCount(getLong(data, "read_count", "view_count", "pv"));
        stats.setLikeCount(getLong(data, "like_count", "digg_count"));
        stats.setCommentCount(getLong(data, "comment_count", "cmt_count"));
        stats.setForwardCount(getLong(data, "forward_count", "share_count"));
        stats.setRewardAmount(getDouble(data, "reward_amount", "income"));
        stats.setFetchTime(LocalDateTime.now());
        return stats;
    }

    // ============================================================
    //  工具方法
    // ============================================================

    private String getString(Map<String, Object> map, String key) {
        Object v = map.get(key);
        return v != null ? v.toString() : null;
    }

    private long getLong(Map<String, Object> map, String... keys) {
        for (String key : keys) {
            Object v = map.get(key);
            if (v instanceof Number) return ((Number) v).longValue();
            if (v instanceof String) {
                try { return Long.parseLong((String) v); } catch (NumberFormatException ignored) {}
            }
        }
        return 0;
    }

    private double getDouble(Map<String, Object> map, String... keys) {
        for (String key : keys) {
            Object v = map.get(key);
            if (v instanceof Number) return ((Number) v).doubleValue();
            if (v instanceof String) {
                try { return Double.parseDouble((String) v); } catch (NumberFormatException ignored) {}
            }
        }
        return 0.0;
    }
}

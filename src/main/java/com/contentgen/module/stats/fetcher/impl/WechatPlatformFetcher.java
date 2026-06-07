package com.contentgen.module.stats.fetcher.impl;

import com.contentgen.module.stats.fetcher.PlatformDataFetcher;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 微信公众平台数据拉取器。
 *
 * 通过微信公众平台 API 拉取文章的阅读量、点赞、评论等数据。
 * 需配置 appId + appSecret 获取 access_token。
 *
 * API 文档：https://developers.weixin.qq.com/doc/offiaccount/
 */
@Slf4j
@Component
public class WechatPlatformFetcher implements PlatformDataFetcher {

    private static final String PLATFORM_NAME = "微信公众号";
    private static final String API_BASE = "https://api.weixin.qq.com";
    private static final long FETCH_INTERVAL_MS = 3000;

    private final RestTemplate restTemplate = new RestTemplate();

    @Override
    public String getPlatformName() { return PLATFORM_NAME; }

    @Override
    public List<FetchedArticle> fetchArticles(String accessToken, LocalDateTime startTime, LocalDateTime endTime) {
        if (!validateAccessToken(accessToken)) return Collections.emptyList();

        List<FetchedArticle> articles = new ArrayList<>();
        try {
            // 获取素材列表（已发布文章）
            String url = API_BASE + "/cgi-bin/material/batchget_material?access_token=" + accessToken;
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("type", "news");
            body.put("offset", 0);
            body.put("count", 20);

            Map<String, Object> response = restTemplate.postForObject(url, body, Map.class);
            if (response != null && response.containsKey("item")) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> items = (List<Map<String, Object>>) response.get("item");
                for (Map<String, Object> item : items) {
                    FetchedArticle article = parseArticle(item);
                    if (article != null) articles.add(article);
                }
            }
        } catch (Exception e) {
            log.error("微信数据拉取失败: {}", e.getMessage());
        }
        return articles;
    }

    @Override
    public ArticleStats fetchArticleStats(String accessToken, String articleId) {
        if (!validateAccessToken(accessToken) || articleId == null) return null;

        try {
            String url = API_BASE + "/datacube/getarticletotal?access_token=" + accessToken;
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("article_id", articleId);
            // 微信 API 按日期查询，这里用当天
            body.put("begin_date", LocalDateTime.now().minusDays(7).format(DateTimeFormatter.ofPattern("yyyy-MM-dd")));
            body.put("end_date", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd")));

            Map<String, Object> response = restTemplate.postForObject(url, body, Map.class);
            if (response != null && response.containsKey("data")) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> dataList = (List<Map<String, Object>>) response.get("data");
                if (dataList != null && !dataList.isEmpty()) {
                    // 取最近一天的统计数据
                    Map<String, Object> latest = dataList.get(dataList.size() - 1);
                    return parseStats(latest);
                }
            }
        } catch (Exception e) {
            log.debug("微信单篇文章拉取失败: {}", e.getMessage());
        }

        ArticleStats stats = new ArticleStats();
        stats.setFetchTime(LocalDateTime.now());
        return stats;
    }

    @Override
    public RevenueData fetchRevenue(String accessToken) {
        // 微信没有公开的收益 API，返回空数据
        RevenueData revenue = new RevenueData();
        revenue.setPlatform(PLATFORM_NAME);
        revenue.setFetchTime(LocalDateTime.now());
        return revenue;
    }

    @Override
    public boolean validateAccessToken(String accessToken) {
        return accessToken != null && !accessToken.isEmpty() && !accessToken.startsWith("mock_");
    }

    @Override
    public long getRecommendedFetchIntervalMs() { return FETCH_INTERVAL_MS; }

    @Override
    public boolean supports(String platformName) { return PLATFORM_NAME.equals(platformName); }

    private FetchedArticle parseArticle(Map<String, Object> item) {
        try {
            FetchedArticle article = new FetchedArticle();
            @SuppressWarnings("unchecked")
            Map<String, Object> content = (Map<String, Object>) item.get("content");
            if (content != null) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> newsItem = (List<Map<String, Object>>) content.get("news_item");
                if (newsItem != null && !newsItem.isEmpty()) {
                    Map<String, Object> first = newsItem.get(0);
                    article.setArticleId((String) first.get("thumb_media_id"));
                    article.setTitle((String) first.get("title"));
                    article.setUrl((String) first.get("url"));
                }
            }
            article.setPublishTime(LocalDateTime.now());
            return article;
        } catch (Exception e) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private ArticleStats parseStats(Map<String, Object> data) {
        ArticleStats stats = new ArticleStats();
        try {
            List<Map<String, Object>> details = (List<Map<String, Object>>) data.get("details");
            if (details != null && !details.isEmpty()) {
                Map<String, Object> dayData = details.get(details.size() - 1);
                stats.setViewCount(getLong(dayData, "int_page_read_user", "read_count"));
                stats.setLikeCount(getLong(dayData, "like_count"));
                stats.setCommentCount(getLong(dayData, "comment_count"));
                stats.setForwardCount(getLong(dayData, "share_count", "share_user"));
            }
        } catch (Exception ignored) {}
        stats.setFetchTime(LocalDateTime.now());
        return stats;
    }

    private long getLong(Map<String, Object> map, String... keys) {
        for (String key : keys) {
            Object v = map.get(key);
            if (v instanceof Number) return ((Number) v).longValue();
        }
        return 0;
    }
}

package com.contentgen.module.stats.fetcher.impl;

import com.contentgen.module.stats.fetcher.PlatformDataFetcher;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 知乎数据拉取器。
 *
 * 通过知乎开放平台 API（需申请）拉取文章/回答的曝光量、
 * 赞同数、评论数等数据。
 */
@Slf4j
@Component
public class ZhihuPlatformFetcher implements PlatformDataFetcher {

    private static final String PLATFORM_NAME = "知乎";
    private static final String API_BASE = "https://api.zhihu.com";
    private static final long FETCH_INTERVAL_MS = 2000;

    private final RestTemplate restTemplate = new RestTemplate();

    @Override
    public String getPlatformName() { return PLATFORM_NAME; }

    @Override
    public List<FetchedArticle> fetchArticles(String accessToken, LocalDateTime startTime, LocalDateTime endTime) {
        if (!validateAccessToken(accessToken)) return Collections.emptyList();

        List<FetchedArticle> articles = new ArrayList<>();
        try {
            String url = API_BASE + "/me/articles?access_token=" + accessToken
                    + "&limit=20&offset=0";
            Map<String, Object> response = restTemplate.getForObject(url, Map.class);
            if (response != null && response.containsKey("data")) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> dataList = (List<Map<String, Object>>) response.get("data");
                for (Map<String, Object> item : dataList) {
                    FetchedArticle article = new FetchedArticle();
                    article.setArticleId((String) item.get("id"));
                    article.setTitle((String) item.get("title"));
                    article.setUrl((String) item.get("url"));
                    String published = (String) item.get("published_at");
                    if (published != null) {
                        article.setPublishTime(LocalDateTime.parse(published.replace("T", " ").substring(0, 19),
                                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
                    }
                    ArticleStats stats = new ArticleStats();
                    stats.setViewCount(getLong(item, "visit_count", "view_count"));
                    stats.setLikeCount(getLong(item, "voteup_count", "like_count"));
                    stats.setCommentCount(getLong(item, "comment_count"));
                    stats.setForwardCount(getLong(item, "share_count"));
                    stats.setFetchTime(LocalDateTime.now());
                    article.setStats(stats);
                    articles.add(article);
                }
            }
        } catch (Exception e) {
            log.error("知乎数据拉取失败: {}", e.getMessage());
        }
        return articles;
    }

    @Override
    public ArticleStats fetchArticleStats(String accessToken, String articleId) {
        if (!validateAccessToken(accessToken) || articleId == null) return null;
        try {
            String url = API_BASE + "/articles/" + articleId + "?access_token=" + accessToken + "&include=voteup_count,comment_count,visit_count";
            Map<String, Object> response = restTemplate.getForObject(url, Map.class);
            if (response != null) {
                ArticleStats stats = new ArticleStats();
                stats.setViewCount(getLong(response, "visit_count"));
                stats.setLikeCount(getLong(response, "voteup_count"));
                stats.setCommentCount(getLong(response, "comment_count"));
                stats.setFetchTime(LocalDateTime.now());
                return stats;
            }
        } catch (Exception e) {
            log.debug("知乎单篇拉取失败: {}", e.getMessage());
        }
        return null;
    }

    @Override
    public RevenueData fetchRevenue(String accessToken) {
        // 知乎没有直接的收益API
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

    private long getLong(Map<String, Object> map, String... keys) {
        for (String key : keys) {
            Object v = map.get(key);
            if (v instanceof Number) return ((Number) v).longValue();
        }
        return 0;
    }
}

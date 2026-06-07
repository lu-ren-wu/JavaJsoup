package com.contentgen.module.stats.fetcher;

import com.contentgen.entity.PublishRecord;
import com.contentgen.repository.ContentRepository;
import com.contentgen.repository.PublishRecordRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Collectors;

/**
 * 平台数据拉取注册中心。
 *
 * 负责：
 * 1. 管理所有 PlatformDataFetcher 实例
 * 2. 定时异步拉取各平台数据
 * 3. 将拉取到的数据写入 MySQL（更新 Content 和 PublishRecord）
 *
 * 实现了 README 中的描述：
 * "通过Java多线程异步拉取各平台后台的阅读、点赞、粉丝增长及收益数据"
 */
@Slf4j
@Component
public class PlatformDataFetcherRegistry {

    @Autowired(required = false)
    private List<PlatformDataFetcher> fetchers;

    @Autowired
    private ContentRepository contentRepository;

    @Autowired
    private PublishRecordRepository publishRecordRepository;

    private final Map<String, PlatformDataFetcher> fetcherMap = new ConcurrentHashMap<>();
    private final Map<String, FetchStats> fetchStatsMap = new ConcurrentHashMap<>();
    private ExecutorService fetchExecutor;

    @PostConstruct
    public void init() {
        fetchExecutor = Executors.newFixedThreadPool(5);

        if (fetchers != null) {
            for (PlatformDataFetcher fetcher : fetchers) {
                fetcherMap.put(fetcher.getPlatformName(), fetcher);
                fetchStatsMap.put(fetcher.getPlatformName(), new FetchStats());
                log.info("注册平台数据拉取器: {}", fetcher.getPlatformName());
            }
        }

        log.info("平台数据拉取注册中心初始化完成，共 {} 个拉取器", fetcherMap.size());
    }

    /**
     * 拉取所有平台的数据并更新到数据库。
     */
    public void fetchAllPlatforms() {
        List<CompletableFuture<Void>> futures = fetcherMap.values().stream()
                .map(fetcher -> CompletableFuture.runAsync(() -> {
                    try {
                        fetchPlatform(fetcher.getPlatformName());
                    } catch (Exception e) {
                        log.error("拉取平台 {} 数据失败: {}", fetcher.getPlatformName(), e.getMessage());
                    }
                }, fetchExecutor))
                .collect(Collectors.toList());

        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
        log.info("所有平台数据拉取完成");
    }

    /**
     * 拉取指定平台的数据。
     */
    public FetchResult fetchPlatform(String platformName) {
        PlatformDataFetcher fetcher = fetcherMap.get(platformName);
        if (fetcher == null) {
            log.warn("未找到平台 {} 的数据拉取器", platformName);
            return FetchResult.notFound(platformName);
        }

        FetchStats stats = fetchStatsMap.get(platformName);
        FetchResult result = new FetchResult(platformName);
        long startTime = System.currentTimeMillis();

        try {
            // 1. 从数据库获取该平台已发布的文章
            List<PublishRecord> publishedRecords = publishRecordRepository.findByPlatform(platformName);
            log.info("开始拉取平台 {} 的数据，共 {} 条发布记录", platformName, publishedRecords.size());

            int updatedCount = 0;
            int skippedCount = 0;

            for (PublishRecord record : publishedRecords) {
                try {
                    if (record.getArticleId() == null) continue;

                    // 2. 拉取单篇文章的统计数据
                    PlatformDataFetcher.ArticleStats articleStats = fetcher.fetchArticleStats(
                            getAccessToken(platformName), record.getArticleId());

                    if (articleStats != null) {
                        // 3. 更新 PublishRecord
                        record.setViewCount((int) articleStats.getViewCount());
                        record.setLikeCount((int) articleStats.getLikeCount());
                        record.setCommentCount((int) articleStats.getCommentCount());
                        record.setForwardCount((int) articleStats.getForwardCount());
                        record.setRewardAmount(articleStats.getRewardAmount());
                        publishRecordRepository.save(record);

                        // 4. 同步更新 Content
                        if (record.getContentId() != null) {
                            contentRepository.findById(record.getContentId()).ifPresent(content -> {
                                content.setViewCount(content.getViewCount() != null ?
                                        Math.max(content.getViewCount(), (int) articleStats.getViewCount()) : (int) articleStats.getViewCount());
                                content.setLikeCount(content.getLikeCount() != null ?
                                        Math.max(content.getLikeCount(), (int) articleStats.getLikeCount()) : (int) articleStats.getLikeCount());
                                content.setCommentCount(content.getCommentCount() != null ?
                                        Math.max(content.getCommentCount(), (int) articleStats.getCommentCount()) : (int) articleStats.getCommentCount());
                                content.setRewardAmount(content.getRewardAmount() != null ?
                                        Math.max(content.getRewardAmount(), articleStats.getRewardAmount()) : articleStats.getRewardAmount());
                                contentRepository.save(content);
                            });
                        }

                        updatedCount++;
                    } else {
                        skippedCount++;
                    }

                    // 控制调用频率
                    Thread.sleep(fetcher.getRecommendedFetchIntervalMs());

                } catch (Exception e) {
                    log.warn("拉取文章 {} 数据失败: {}", record.getArticleId(), e.getMessage());
                    skippedCount++;
                }
            }

            // 5. 更新统计信息
            stats.setLastFetchTime(LocalDateTime.now());
            stats.setTotalFetched(stats.getTotalFetched() + updatedCount);
            stats.setLastFetchDurationMs(System.currentTimeMillis() - startTime);

            result.setSuccess(true);
            result.setUpdatedCount(updatedCount);
            result.setSkippedCount(skippedCount);
            result.setDurationMs(System.currentTimeMillis() - startTime);

            log.info("平台 {} 数据拉取完成: 更新 {} 条, 跳过 {} 条, 耗时 {}ms",
                    platformName, updatedCount, skippedCount, result.getDurationMs());

        } catch (Exception e) {
            stats.setLastError(e.getMessage());
            result.setSuccess(false);
            result.setError(e.getMessage());
            log.error("拉取平台 {} 数据失败: {}", platformName, e.getMessage());
        }

        return result;
    }

    /**
     * 定时任务：每 5 小时拉取一次所有平台数据。
     */
    @Scheduled(fixedRate = 5 * 60 * 60 * 1000)
    public void scheduledFetch() {
        log.info("执行定时数据拉取任务...");
        fetchAllPlatforms();
    }

    /**
     * 获取平台统计概览。
     */
    public Map<String, Object> getFetchOverview() {
        Map<String, Object> overview = new LinkedHashMap<>();
        Map<String, Object> platformDetails = new LinkedHashMap<>();

        for (Map.Entry<String, FetchStats> entry : fetchStatsMap.entrySet()) {
            Map<String, Object> detail = new LinkedHashMap<>();
            detail.put("lastFetchTime", entry.getValue().getLastFetchTime());
            detail.put("totalFetched", entry.getValue().getTotalFetched());
            detail.put("lastFetchDurationMs", entry.getValue().getLastFetchDurationMs());
            detail.put("lastError", entry.getValue().getLastError());
            platformDetails.put(entry.getKey(), detail);
        }

        overview.put("totalFetchers", fetcherMap.size());
        overview.put("platforms", platformDetails);
        return overview;
    }

    /** 获取已注册的平台列表 */
    public Set<String> getSupportedPlatforms() {
        return fetcherMap.keySet();
    }

    /** 获取 accessToken（简化实现，实际应从数据库读取） */
    private String getAccessToken(String platform) {
        return "mock_access_token_for_" + platform;
    }

    // ============================================================
    //  内部类
    // ============================================================

    public static class FetchResult {
        private final String platform;
        private boolean success;
        private int updatedCount;
        private int skippedCount;
        private long durationMs;
        private String error;

        public FetchResult(String platform) { this.platform = platform; }

        public static FetchResult notFound(String platform) {
            FetchResult r = new FetchResult(platform);
            r.setSuccess(false);
            r.setError("未找到适配器");
            return r;
        }

        public String getPlatform() { return platform; }
        public boolean isSuccess() { return success; }
        public void setSuccess(boolean success) { this.success = success; }
        public int getUpdatedCount() { return updatedCount; }
        public void setUpdatedCount(int updatedCount) { this.updatedCount = updatedCount; }
        public int getSkippedCount() { return skippedCount; }
        public void setSkippedCount(int skippedCount) { this.skippedCount = skippedCount; }
        public long getDurationMs() { return durationMs; }
        public void setDurationMs(long durationMs) { this.durationMs = durationMs; }
        public String getError() { return error; }
        public void setError(String error) { this.error = error; }
    }

    private static class FetchStats {
        private LocalDateTime lastFetchTime;
        private long totalFetched;
        private long lastFetchDurationMs;
        private String lastError;

        LocalDateTime getLastFetchTime() { return lastFetchTime; }
        void setLastFetchTime(LocalDateTime t) { this.lastFetchTime = t; }
        long getTotalFetched() { return totalFetched; }
        void setTotalFetched(long v) { this.totalFetched = v; }
        long getLastFetchDurationMs() { return lastFetchDurationMs; }
        void setLastFetchDurationMs(long v) { this.lastFetchDurationMs = v; }
        String getLastError() { return lastError; }
        void setLastError(String e) { this.lastError = e; }
    }
}

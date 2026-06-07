package com.contentgen.module.stats;

import com.contentgen.entity.Content;
import com.contentgen.entity.PublishRecord;
import com.contentgen.repository.ContentRepository;
import com.contentgen.repository.PublishRecordRepository;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

@Service
@Slf4j
public class DataAggregationService {

    @Autowired
    private ContentRepository contentRepository;

    @Autowired
    private PublishRecordRepository publishRecordRepository;

    private ExecutorService executorService;

    private final Map<String, PlatformStats> cachedStats = new ConcurrentHashMap<>();
    private long lastUpdateTime = 0;
    private static final long CACHE_EXPIRE_MS = 300000;

    @PostConstruct
    public void init() {
        executorService = Executors.newFixedThreadPool(3);
        log.info("数据聚合服务初始化完成");
    }

    public DashboardData getDashboardData() {
        DashboardData data = new DashboardData();

        data.setTotalContent(contentRepository.count());

        List<Content> allContent = contentRepository.findAll();
        data.setTotalViewCount(allContent.stream().mapToLong(c -> c.getViewCount() != null ? c.getViewCount() : 0).sum());
        data.setTotalLikeCount(allContent.stream().mapToLong(c -> c.getLikeCount() != null ? c.getLikeCount() : 0).sum());
        data.setTotalReward(allContent.stream().mapToDouble(c -> c.getRewardAmount() != null ? c.getRewardAmount() : 0).sum());

        List<PublishRecord> allRecords = publishRecordRepository.findAll();
        data.setTotalPublishCount(allRecords.size());
        data.setSuccessPublishCount((int) allRecords.stream().filter(r -> "success".equals(r.getStatus())).count());

        data.setPlatformStats(getPlatformStatsList());

        data.setUpdateTime(System.currentTimeMillis());

        return data;
    }

    public List<PlatformStats> getPlatformStatsList() {
        List<String> platforms = Arrays.asList("微信公众号", "头条号", "小红书", "百家号", "微博", "抖音");

        List<PlatformStats> statsList = new ArrayList<>();
        for (String platform : platforms) {
            PlatformStats stats = getPlatformStats(platform);
            if (stats != null && stats.getTotalPublish() > 0) {
                statsList.add(stats);
            }
        }
        return statsList;
    }

    public PlatformStats getPlatformStats(String platform) {
        PlatformStats stats = new PlatformStats();
        stats.setPlatform(platform);

        List<Content> contents = contentRepository.findByPlatform(platform);
        stats.setTotalPublish(contents.size());
        stats.setTotalView(contents.stream().mapToLong(c -> c.getViewCount() != null ? c.getViewCount() : 0).sum());
        stats.setTotalLike(contents.stream().mapToLong(c -> c.getLikeCount() != null ? c.getLikeCount() : 0).sum());
        stats.setTotalComment(contents.stream().mapToLong(c -> c.getCommentCount() != null ? c.getCommentCount() : 0).sum());
        stats.setTotalReward(contents.stream().mapToDouble(c -> c.getRewardAmount() != null ? c.getRewardAmount() : 0).sum());

        if (stats.getTotalPublish() > 0) {
            stats.setAvgView(stats.getTotalView() / stats.getTotalPublish());
            stats.setAvgLike(stats.getTotalLike() / stats.getTotalPublish());
        }

        return stats;
    }

    public Map<String, List<DailyStats>> getDailyStats(String platform, int days) {
        LocalDateTime startTime = LocalDateTime.now().minusDays(days);

        List<Content> contents;
        if (platform == null || platform.isEmpty()) {
            contents = contentRepository.findAll();
        } else {
            contents = contentRepository.findByPlatformAndCreatedAtAfter(platform, startTime);
        }

        Map<String, List<DailyStats>> statsMap = new ConcurrentHashMap<>();
        List<String> platforms = contents.stream()
            .map(Content::getPlatform)
            .filter(Objects::nonNull)
            .distinct()
            .collect(Collectors.toList());

        for (String p : platforms) {
            statsMap.put(p, new ArrayList<>());
        }

        contents.stream()
            .filter(c -> c.getCreatedAt() != null)
            .filter(c -> c.getCreatedAt().isAfter(startTime))
            .forEach(c -> {
                String dateKey = c.getCreatedAt().toLocalDate().toString();
                String p = c.getPlatform();

                if (p != null && statsMap.containsKey(p)) {
                    DailyStats daily = statsMap.get(p).stream()
                        .filter(d -> d.getDate().equals(dateKey))
                        .findFirst()
                        .orElseGet(() -> {
                            DailyStats newDaily = new DailyStats();
                            newDaily.setDate(dateKey);
                            statsMap.get(p).add(newDaily);
                            return newDaily;
                        });

                    daily.setPublishCount(daily.getPublishCount() + 1);
                    daily.setViewCount(daily.getViewCount() + (c.getViewCount() != null ? c.getViewCount() : 0));
                    daily.setLikeCount(daily.getLikeCount() + (c.getLikeCount() != null ? c.getLikeCount() : 0));
                }
            });

        statsMap.values().forEach(list -> list.sort(Comparator.comparing(DailyStats::getDate)));

        return statsMap;
    }

    public List<Content> getTopContents(String platform, int limit, String sortBy) {
        List<Content> contents = contentRepository.findByPlatform(platform);

        if ("view".equals(sortBy)) {
            return contents.stream()
                .sorted(Comparator.comparing(Content::getViewCount, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(limit)
                .collect(Collectors.toList());
        } else if ("like".equals(sortBy)) {
            return contents.stream()
                .sorted(Comparator.comparing(Content::getLikeCount, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(limit)
                .collect(Collectors.toList());
        } else if ("reward".equals(sortBy)) {
            return contents.stream()
                .sorted(Comparator.comparing(Content::getRewardAmount, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(limit)
                .collect(Collectors.toList());
        }

        return contents.stream().limit(limit).collect(Collectors.toList());
    }

    @Scheduled(fixedRate = 300000)
    public void refreshCache() {
        log.debug("刷新数据聚合缓存...");
        lastUpdateTime = System.currentTimeMillis();
    }

    public void asyncRefreshStats(String platform) {
        executorService.submit(() -> {
            try {
                getPlatformStats(platform);
                log.debug("异步刷新 {} 统计数据完成", platform);
            } catch (Exception e) {
                log.error("异步刷新统计数据失败: {}", e.getMessage());
            }
        });
    }

    public Map<String, Object> getRevenueStats() {
        Map<String, Object> stats = new HashMap<>();

        List<PlatformStats> allStats = getPlatformStatsList();
        double totalRevenue = allStats.stream().mapToDouble(PlatformStats::getTotalReward).sum();

        stats.put("totalRevenue", totalRevenue);
        stats.put("platformRevenue", allStats.stream()
            .filter(s -> s.getTotalReward() > 0)
            .sorted(Comparator.comparing(PlatformStats::getTotalReward, Comparator.reverseOrder()))
            .collect(Collectors.toList()));

        String topPlatform = allStats.stream()
            .max(Comparator.comparing(PlatformStats::getTotalReward))
            .map(PlatformStats::getPlatform)
            .orElse("N/A");
        stats.put("topPlatform", topPlatform);

        return stats;
    }

    @Data
    public static class DashboardData {
        private long totalContent;
        private long totalViewCount;
        private long totalLikeCount;
        private double totalReward;
        private int totalPublishCount;
        private int successPublishCount;
        private List<PlatformStats> platformStats;
        private long updateTime;
    }

    @Data
    public static class PlatformStats {
        private String platform;
        private int totalPublish;
        private long totalView;
        private long totalLike;
        private long totalComment;
        private double totalReward;
        private long avgView;
        private long avgLike;
    }

    @Data
    public static class DailyStats {
        private String date;
        private int publishCount;
        private long viewCount;
        private long likeCount;
    }
}
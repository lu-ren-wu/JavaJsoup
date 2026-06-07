package com.contentgen.module.topic.hotword;

import com.contentgen.entity.Topic;
import com.contentgen.repository.TopicRepository;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 行业热词聚合服务。
 *
 * 统一管理多个第三方热词数据源（百度指数、新榜等），
 * 提供合并、去重、排序后的热词列表。
 *
 * 核心能力：
 * 1. 多源聚合 — 从多个数据源获取热词，合并去重
 * 2. 智能排序 — 综合热度指数 + 来源权重排序
 * 3. 定时刷新 — 按各数据源推荐频率自动刷新
 * 4. 一键选题 — 热词 → 一键创建 Topic 选题
 */
@Slf4j
@Service
public class HotWordService {

    @Autowired(required = false)
    private List<HotWordSource> sources;

    @Autowired
    private TopicRepository topicRepository;

    /** 聚合后的热词缓存 */
    private List<AggregatedHotWord> aggregatedCache = new ArrayList<>();

    /** 各源最后刷新时间 */
    private final Map<String, Long> lastRefreshTime = new ConcurrentHashMap<>();

    /** 缓存过期时间 */
    private volatile long cacheExpireTime = 0;
    private static final long CACHE_TTL_MS = 10 * 60 * 1000; // 10分钟

    @PostConstruct
    public void init() {
        if (sources != null && !sources.isEmpty()) {
            log.info("热词聚合服务初始化完成，共 {} 个数据源: {}",
                    sources.size(),
                    sources.stream().map(HotWordSource::getSourceName).collect(Collectors.toList()));
        } else {
            log.warn("热词聚合服务初始化完成，但无可用数据源");
        }
    }

    /**
     * 获取聚合热词列表。
     * 支持按分类筛选和按热度排序。
     */
    public List<AggregatedHotWord> getHotWords(String category, int count) {
        // 读缓存（同步块保证读取时 refresh() 已完成写入）
        List<AggregatedHotWord> snapshot;
        boolean needsRefresh;

        synchronized (this) {
            snapshot = aggregatedCache;
            needsRefresh = snapshot.isEmpty() || System.currentTimeMillis() >= cacheExpireTime;
        }

        if (needsRefresh) {
            refresh();
            synchronized (this) {
                snapshot = aggregatedCache;
            }
        }

        if (snapshot.isEmpty()) {
            return Collections.emptyList();
        }

        return filterAndSort(snapshot, category, count);
    }

    private List<AggregatedHotWord> filterAndSort(List<AggregatedHotWord> source, String category, int count) {
        return source.stream()
                .filter(w -> category == null || category.isEmpty() || category.equals("all")
                        || category.equals(w.getCategory()))
                .limit(count)
                .collect(Collectors.toList());
    }

    /**
     * 从所有数据源刷新热词。
     */
    public synchronized void refresh() {
        if (sources == null || sources.isEmpty()) {
            log.debug("无可用的热词数据源");
            return;
        }

        Map<String, AggregatedHotWord> merged = new LinkedHashMap<>();

        for (HotWordSource source : sources) {
            if (!source.isAvailable()) {
                log.debug("数据源 {} 不可用，跳过", source.getSourceName());
                continue;
            }

            try {
                // 检查是否达到刷新间隔
                long lastRefresh = lastRefreshTime.getOrDefault(source.getSourceName(), 0L);
                long interval = source.getRecommendedRefreshIntervalMs();
                if (System.currentTimeMillis() - lastRefresh < interval) {
                    log.debug("数据源 {} 未到刷新间隔（上次刷新: {}ms前）",
                            source.getSourceName(), System.currentTimeMillis() - lastRefresh);
                    continue;
                }

                List<HotWordSource.HotWord> words = source.fetchHotWords(100);
                lastRefreshTime.put(source.getSourceName(), System.currentTimeMillis());

                for (HotWordSource.HotWord w : words) {
                    AggregatedHotWord agg = merged.get(w.getWord());
                    if (agg == null) {
                        agg = new AggregatedHotWord();
                        agg.setWord(w.getWord());
                        agg.setCategory(w.getCategory());
                        agg.setSources(new ArrayList<>());
                        agg.setHeatScore(0);
                        merged.put(w.getWord(), agg);
                    }

                    agg.getSources().add(source.getSourceName());

                    // 综合热度 = 各源热度加权平均
                    // 权重：新榜 1.0, 百度指数 0.9, 其他 0.8
                    double weight = getSourceWeight(source.getSourceName());
                    agg.setHeatScore((int) (agg.getHeatScore() + w.getHeatScore() * weight));

                    // 取最高优先级分类
                    if (w.getCategory() != null && !w.getCategory().isEmpty()) {
                        agg.setCategory(w.getCategory());
                    }
                }

                log.debug("数据源 {} 刷新完成，获取 {} 条热词", source.getSourceName(), words.size());

            } catch (Exception e) {
                log.warn("数据源 {} 刷新异常: {}", source.getSourceName(), e.getMessage());
            }
        }

        // 转换为列表并按热度排序
        aggregatedCache = new ArrayList<>(merged.values());
        aggregatedCache.sort((a, b) -> b.getHeatScore() - a.getHeatScore());
        cacheExpireTime = System.currentTimeMillis() + CACHE_TTL_MS;

        log.info("热词聚合刷新完成，共 {} 个热词（来自 {} 个数据源）",
                aggregatedCache.size(), sources.size());
    }

    /**
     * 将热词一键创建为选题。
     */
    public List<Topic> createTopicsFromHotWords(List<String> words, String platform) {
        List<Topic> created = new ArrayList<>();
        Map<String, AggregatedHotWord> wordMap = new HashMap<>();
        for (AggregatedHotWord hw : aggregatedCache) {
            wordMap.put(hw.getWord(), hw);
        }

        for (String word : words) {
            AggregatedHotWord hw = wordMap.get(word);
            if (hw == null) continue;

            Topic topic = new Topic();
            topic.setTitle(hw.getWord());
            topic.setDescription("来自 " + String.join(", ", hw.getSources()) + " 热词推荐");
            topic.setTargetPlatform(platform);
            topic.setKeywords(hw.getWord());
            topic.setHeatScore(hw.getHeatScore());
            topic.setSourceType("HOTWORD");
            topic.setStatus("DRAFT");

            topicRepository.save(topic);
            created.add(topic);
            log.info("热词创建选题: word='{}', heat={}, platform={}", hw.getWord(), hw.getHeatScore(), platform);
        }

        return created;
    }

    /**
     * 获取各数据源状态。
     */
    public List<HotWordSource.SourceStats> getSourceStats() {
        if (sources == null) return Collections.emptyList();
        return sources.stream()
                .map(HotWordSource::getStats)
                .collect(Collectors.toList());
    }

    private double getSourceWeight(String sourceName) {
        if ("新榜".equals(sourceName)) return 1.0;
        if ("百度指数".equals(sourceName)) return 0.9;
        return 0.8;
    }

    /**
     * 定时刷新（每 30 分钟）。
     */
    @Scheduled(fixedRate = 30 * 60 * 1000)
    public void scheduledRefresh() {
        log.info("执行定时热词刷新...");
        refresh();
    }

    // ============================================================
    //  聚合热词 Bean
    // ============================================================

    @Data
    public static class AggregatedHotWord {
        private String word;
        private int heatScore;
        private String category;
        private List<String> sources;

        public String getWord() { return word; }
        public void setWord(String word) { this.word = word; }
        public int getHeatScore() { return heatScore; }
        public void setHeatScore(int heatScore) { this.heatScore = heatScore; }
        public String getCategory() { return category; }
        public void setCategory(String category) { this.category = category; }
        public List<String> getSources() { return sources; }
        public void setSources(List<String> sources) { this.sources = sources; }
    }
}

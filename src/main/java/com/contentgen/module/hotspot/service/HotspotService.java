package com.contentgen.module.hotspot.service;

import com.contentgen.entity.Hotspot;
import com.contentgen.module.hotspot.filter.KeywordExtractor;
import com.contentgen.repository.HotspotRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 热点参考服务。
 *
 * <p>项目定位调整（README §1）后已不再主动爬取平台热榜。
 * 本服务只负责：
 * <ol>
 *   <li>从 {@code tb_hotspot} 表读取已落库的热点数据</li>
 *   <li>从标题中提取关键词并做 24h 频次 / 趋势聚合</li>
 *   <li>提供摘要查询给前端</li>
 * </ol>
 *
 * <p>热点的"采集"由外部数据源（人工录入 / 第三方合法 API）通过
 * {@code HotspotController#saveHotspotData} 写入数据库。
 */
@Service
@Slf4j
public class HotspotService {

    @Autowired
    private KeywordExtractor keywordExtractor;

    @Autowired
    private HotspotRepository hotspotRepository;

    @PostConstruct
    public void init() {
        log.info("热点参考服务初始化完成（DB 模式）");
    }

    /**
     * 返回近 24h 关键词频次 + 趋势摘要。
     */
    public Map<String, Object> getHotspotSummary() {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("keywords", buildKeywordsFromDatabase());
        summary.put("totalHotspots", hotspotRepository.count());
        summary.put("generatedAt", LocalDateTime.now());
        return summary;
    }

    /**
     * 兼容旧接口：返回空列表（已无平台爬虫）。
     */
    public List<String> getSupportedPlatforms() {
        return Collections.emptyList();
    }

    /**
     * 从 tb_hotspot 表读取近 24 小时的热点数据，提取关键词并统计频次和趋势。
     */
    private List<Map<String, Object>> buildKeywordsFromDatabase() {
        LocalDateTime now          = LocalDateTime.now();
        LocalDateTime recentStart  = now.minusHours(24);
        LocalDateTime olderStart   = now.minusHours(48);
        LocalDateTime olderEnd     = now.minusHours(24);

        List<Hotspot> recentHotspots = hotspotRepository.findByCrawlTimeBetween(recentStart, now);
        List<Hotspot> olderHotspots  = hotspotRepository.findByCrawlTimeBetween(olderStart, olderEnd);

        Map<String, Long> recentCounts = countKeywords(recentHotspots);
        Map<String, Long> olderCounts  = countKeywords(olderHotspots);

        return recentCounts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(50)
                .map(entry -> {
                    Map<String, Object> item = new HashMap<>();
                    item.put("word", entry.getKey());
                    item.put("count", entry.getValue().intValue());
                    Long oldVal = olderCounts.getOrDefault(entry.getKey(), 0L);
                    item.put("trend", entry.getValue() > oldVal ? 1 : 0);
                    return item;
                })
                .collect(Collectors.toList());
    }

    private Map<String, Long> countKeywords(List<Hotspot> hotspots) {
        Map<String, Long> countMap = new HashMap<>();
        for (Hotspot h : hotspots) {
            String title = h.getTitle();
            if (title == null || title.isEmpty()) continue;
            for (String word : keywordExtractor.extractFromText(title)) {
                countMap.merge(word, 1L, Long::sum);
            }
        }
        return countMap;
    }
}

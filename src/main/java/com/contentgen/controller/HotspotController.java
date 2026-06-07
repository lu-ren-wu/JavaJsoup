package com.contentgen.controller;

import com.contentgen.common.result.Result;
import com.contentgen.entity.Hotspot;
import com.contentgen.module.hotspot.dto.HotspotSaveRequest;
import com.contentgen.module.hotspot.service.HotspotService;
import com.contentgen.repository.HotspotRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 热点参考 API。
 *
 * <p>v1 起不再主动爬取平台热榜；热点数据由"人工录入 / 第三方合法 API"
 * 通过 {@code POST /hotspot/save} 写入数据库。
 * <p>{@code GET /hotspot/summary} 返回近 24h 关键词频次 + 趋势。
 */
@RestController
@RequestMapping("/hotspot")
@Slf4j
public class HotspotController {

    @Autowired
    private HotspotService hotspotService;

    @Autowired
    private HotspotRepository hotspotRepository;

    @GetMapping("/summary")
    public Result<Map<String, Object>> getSummary() {
        return Result.success(hotspotService.getHotspotSummary(), "获取成功");
    }

    /**
     * 兼容旧接口：始终返回空列表（v1 起不再支持平台爬虫）。
     */
    @GetMapping("/platforms")
    public Result<List<String>> getPlatforms() {
        return Result.success(hotspotService.getSupportedPlatforms(), "获取成功");
    }

    /**
     * 热点数据分页查询。
     *
     * <p>支持按平台、关键词聚类、状态过滤，按抓取时间倒序返回。供前端表格展示。
     *
     * @param platform     平台（可选，如 抖音 / 微博，传 null 或空表示全部）
     * @param keywordCluster 关键词聚类（可选，模糊匹配）
     * @param status       状态（可选，如 pending / used）
     * @param page         页码（从 1 开始，默认 1）
     * @param size         每页条数（默认 20，最大 200）
     */
    @GetMapping("/list")
    public Result<Map<String, Object>> listHotspots(
            @RequestParam(required = false) String platform,
            @RequestParam(required = false) String keywordCluster,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        try {
            int safeSize = Math.min(Math.max(size, 1), 200);
            int safePage = Math.max(page, 1);
            Pageable pageable = PageRequest.of(safePage - 1, safeSize,
                    Sort.by(Sort.Direction.DESC, "crawlTime"));

            org.springframework.data.domain.Page<Hotspot> resultPage;
            boolean hasFilter = (platform != null && !platform.isEmpty())
                    || (status != null && !status.isEmpty());

            if (hasFilter) {
                String p = (platform != null && !platform.isEmpty()) ? platform : null;
                String s = (status   != null && !status.isEmpty())   ? status   : null;
                resultPage = hotspotRepository.findByFilters(p, s, pageable);
            } else {
                resultPage = hotspotRepository.findAll(pageable);
            }

            List<Hotspot> items = resultPage.getContent();

            // 在 Java 层对 keywordCluster 做模糊过滤（JPA Specification 较重，这里简单处理）
            if (keywordCluster != null && !keywordCluster.isEmpty()) {
                String kc = keywordCluster.toLowerCase();
                items = items.stream()
                        .filter(h -> h.getKeywordCluster() != null
                                && h.getKeywordCluster().toLowerCase().contains(kc))
                        .collect(java.util.stream.Collectors.toList());
            }

            Map<String, Object> data = new HashMap<>();
            data.put("items", items);
            data.put("total", resultPage.getTotalElements());
            data.put("page", safePage);
            data.put("size", safeSize);
            data.put("totalPages", resultPage.getTotalPages());
            return Result.success(data, "查询成功");
        } catch (Exception e) {
            log.error("查询热点列表失败: {}", e.getMessage(), e);
            return Result.error("查询失败: " + e.getMessage());
        }
    }

    @PostMapping("/save")
    public Result<Map<String, Object>> saveHotspotData(@RequestBody HotspotSaveRequest request) {
        try {
            List<HotspotSaveRequest.HotspotData> items = request.getItems();
            if (items == null || items.isEmpty()) {
                return Result.error("数据列表不能为空");
            }

            List<Hotspot> savedList = new ArrayList<>();
            for (HotspotSaveRequest.HotspotData item : items) {
                Hotspot hotspot = Hotspot.builder()
                        .title(item.getTitle())
                        .platform(item.getPlatform() != null ? item.getPlatform() : "抖音")
                        .heatScore(item.getHotValue() != null ? item.getHotValue() : 0)
                        .crawlTime(item.getCrawlTime() != null
                                ? LocalDateTime.parse(item.getCrawlTime().replace("T", " ").substring(0, 19))
                                : LocalDateTime.now())
                        .status("pending")
                        .build();
                savedList.add(hotspotRepository.save(hotspot));
            }

            log.info("成功保存 {} 条热点数据", savedList.size());

            Map<String, Object> result = new java.util.HashMap<>();
            result.put("saved", savedList.size());
            result.put("platform", items.get(0).getPlatform());
            result.put("timestamp", LocalDateTime.now().toString());

            return Result.success(result, "保存成功");
        } catch (Exception e) {
            log.error("保存热点数据失败: {}", e.getMessage(), e);
            return Result.error("保存失败: " + e.getMessage());
        }
    }
}

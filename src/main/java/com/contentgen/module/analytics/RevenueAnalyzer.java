package com.contentgen.module.analytics;

import com.contentgen.entity.Content;
import com.contentgen.repository.ContentRepository;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 收益分析器。
 *
 * 计算每篇内容的投入产出比，帮助运营团队理解真实的盈利状况。
 *
 * 成本维度：
 * - AI Token 费用（DeepSeek API）
 * - 人工审核/编辑时间（折算小时工资）
 * - 代理IP / 工具费用
 * - 服务器/带宽成本（按比例分摊）
 *
 * 收益维度：
 * - 平台分成收入
 * - 广告收入
 * - 引流转化（估算）
 */
@Slf4j
@Component
public class RevenueAnalyzer {

    @Autowired
    private ContentRepository contentRepository;

    /** 每千 Token 成本(元) — DeepSeek API */
    private static final double COST_PER_1K_TOKENS = 0.002;

    /** 人工审核每小时成本(元) */
    private static final double HUMAN_COST_PER_HOUR = 30.0;

    /**
     * 计算单篇内容的 ROI。
     */
    public ROIAnalysis calculateROI(Long contentId) {
        return contentRepository.findById(contentId)
                .map(this::calculate)
                .orElse(null);
    }

    /**
     * 获取全部内容的总 ROI 看板。
     */
    public ROIOverview getOverview() {
        List<Content> all = contentRepository.findAll();
        ROIOverview overview = new ROIOverview();

        overview.totalArticles = all.size();
        overview.totalRevenue = all.stream().mapToDouble(c -> c.getRewardAmount() != null ? c.getRewardAmount() : 0).sum();
        overview.totalAiCost = all.size() * estimateAiCost(1000); // 估算值
        overview.totalHumanCost = all.size() * estimateHumanCost(1);
        overview.totalCost = overview.totalAiCost + overview.totalHumanCost;
        overview.netProfit = overview.totalRevenue - overview.totalCost;
        overview.roiPercentage = overview.totalCost > 0
                ? (overview.netProfit / overview.totalCost) * 100 : 0;

        // 各平台盈利排名
        overview.platformProfitRanking = all.stream()
                .filter(c -> c.getPlatform() != null)
                .collect(Collectors.groupingBy(
                        Content::getPlatform,
                        Collectors.summarizingDouble(c -> c.getRewardAmount() != null ? c.getRewardAmount() : 0)
                ))
                .entrySet().stream()
                .map(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("platform", e.getKey());
                    m.put("totalRevenue", e.getValue().getSum());
                    m.put("articleCount", e.getValue().getCount());
                    m.put("avgRevenue", e.getValue().getAverage());
                    return m;
                })
                .sorted((a, b) -> Double.compare((Double) b.get("totalRevenue"), (Double) a.get("totalRevenue")))
                .collect(Collectors.toList());

        return overview;
    }

    /**
     * 获取盈利最高的内容 Top 10。
     */
    public List<Content> getTopEarning(int limit) {
        return contentRepository.findAll().stream()
                .filter(c -> c.getRewardAmount() != null && c.getRewardAmount() > 0)
                .sorted(Comparator.comparingDouble(c -> -c.getRewardAmount()))
                .limit(limit)
                .collect(Collectors.toList());
    }

    // ============================================================
    //  内部计算
    // ============================================================

    private ROIAnalysis calculate(Content content) {
        ROIAnalysis roi = new ROIAnalysis();
        roi.contentId = content.getId();
        roi.title = content.getTitle();
        roi.platform = content.getPlatform();
        roi.revenue = content.getRewardAmount() != null ? content.getRewardAmount() : 0;

        // 估算 AI 成本（按字数估 token 数）
        int estimatedTokens = content.getBody() != null ? (int) (content.getBody().length() * 1.5) : 0;
        roi.aiCost = estimatedTokens / 1000.0 * COST_PER_1K_TOKENS;

        // 估算人工成本（按字数估人工审核时间）
        int estimatedMinutes = content.getBody() != null ? Math.max(1, content.getBody().length() / 200) : 1;
        roi.humanCost = estimatedMinutes / 60.0 * HUMAN_COST_PER_HOUR;

        roi.totalCost = roi.aiCost + roi.humanCost;
        roi.profit = roi.revenue - roi.totalCost;
        roi.roiPercentage = roi.totalCost > 0 ? (roi.profit / roi.totalCost) * 100 : 0;

        return roi;
    }

    private double estimateAiCost(int estimatedTokens) {
        return estimatedTokens / 1000.0 * COST_PER_1K_TOKENS;
    }

    private double estimateHumanCost(int estimatedHours) {
        return estimatedHours * HUMAN_COST_PER_HOUR;
    }

    // ============================================================
    //  数据类
    // ============================================================

    @Data
    public static class ROIAnalysis {
        private Long contentId;
        private String title;
        private String platform;
        private double revenue;       // 收入
        private double aiCost;        // AI 成本
        private double humanCost;     // 人工成本
        private double totalCost;     // 总成本
        private double profit;        // 净利润
        private double roiPercentage; // ROI 百分比

        public String getFormattedROI() {
            return String.format("%+.1f%%", roiPercentage);
        }
    }

    @Data
    public static class ROIOverview {
        private int totalArticles;
        private double totalRevenue;
        private double totalAiCost;
        private double totalHumanCost;
        private double totalCost;
        private double netProfit;
        private double roiPercentage;
        private List<Map<String, Object>> platformProfitRanking = new ArrayList<>();
    }
}

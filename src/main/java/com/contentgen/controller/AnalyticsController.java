package com.contentgen.controller;

import com.contentgen.common.result.Result;
import com.contentgen.entity.Content;
import com.contentgen.module.analytics.ABTestManager;
import com.contentgen.module.analytics.PerformanceTracker;
import com.contentgen.module.analytics.RevenueAnalyzer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 数据分析 API。
 *
 * 提供内容效果追踪、A/B 测试、ROI 分析等数据能力，
 * 帮助运营团队用数据指导内容决策。
 */
@RestController
@RequestMapping("/analytics")
@Slf4j
public class AnalyticsController {

    @Autowired
    private PerformanceTracker performanceTracker;

    @Autowired
    private ABTestManager abTestManager;

    @Autowired
    private RevenueAnalyzer revenueAnalyzer;

    // ============================================================
    //  内容效果追踪
    // ============================================================

    @GetMapping("/performance/{contentId}")
    public Result<PerformanceTracker.ContentPerformance> getPerformance(@PathVariable Long contentId) {
        PerformanceTracker.ContentPerformance p = performanceTracker.getPerformance(contentId);
        return p != null ? Result.success(p, "获取成功") : Result.error("内容不存在");
    }

    @GetMapping("/platform/{platform}")
    public Result<PerformanceTracker.PlatformOverview> getPlatformOverview(
            @PathVariable String platform,
            @RequestParam(defaultValue = "30") int days) {
        PerformanceTracker.PlatformOverview overview = performanceTracker.getPlatformOverview(platform, days);
        return Result.success(overview, "获取成功");
    }

    @GetMapping("/top")
    public Result<List<Content>> getTopContent(
            @RequestParam(defaultValue = "10") int limit,
            @RequestParam(defaultValue = "view") String sortBy) {
        return Result.success(performanceTracker.getTopPerforming(limit, sortBy), "获取成功");
    }

    // ============================================================
    //  A/B 测试
    // ============================================================

    @PostMapping("/abtest")
    public Result<ABTestManager.ABTest> createABTest(@RequestBody Map<String, Object> request) {
        String topic = (String) request.get("topic");
        String platform = (String) request.get("platform");
        @SuppressWarnings("unchecked")
        List<String> variants = (List<String>) request.get("variants");

        if (topic == null || platform == null || variants == null || variants.size() < 2) {
            return Result.error("参数不足: 需要 topic, platform, variants(至少2个)");
        }

        ABTestManager.ABTest test = abTestManager.createTest(topic, platform, variants);
        return Result.success(test, "创建成功");
    }

    @PostMapping("/abtest/{testId}/record")
    public Result<String> recordABTest(
            @PathVariable String testId,
            @RequestParam int variantIndex,
            @RequestParam int views,
            @RequestParam int likes,
            @RequestParam int comments,
            @RequestParam double revenue) {
        abTestManager.recordVariantData(testId, variantIndex, views, likes, comments, revenue);
        return Result.success("记录成功");
    }

    @PostMapping("/abtest/{testId}/conclude")
    public Result<ABTestManager.ABTestResult> concludeABTest(@PathVariable String testId) {
        ABTestManager.ABTestResult result = abTestManager.concludeTest(testId);
        return result != null ? Result.success(result, "测试结束") : Result.error("测试不存在");
    }

    @GetMapping("/abtest/running")
    public Result<List<ABTestManager.ABTest>> getRunningTests() {
        return Result.success(abTestManager.getRunningTests(), "获取成功");
    }

    // ============================================================
    //  ROI 分析
    // ============================================================

    @GetMapping("/roi/{contentId}")
    public Result<RevenueAnalyzer.ROIAnalysis> getROI(@PathVariable Long contentId) {
        RevenueAnalyzer.ROIAnalysis roi = revenueAnalyzer.calculateROI(contentId);
        return roi != null ? Result.success(roi, "获取成功") : Result.error("内容不存在");
    }

    @GetMapping("/roi/overview")
    public Result<RevenueAnalyzer.ROIOverview> getROIOverview() {
        return Result.success(revenueAnalyzer.getOverview(), "获取成功");
    }

    @GetMapping("/top-earning")
    public Result<List<Content>> getTopEarning(@RequestParam(defaultValue = "10") int limit) {
        return Result.success(revenueAnalyzer.getTopEarning(limit), "获取成功");
    }
}

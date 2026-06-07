package com.contentgen.controller;

import com.contentgen.common.result.Result;
import com.contentgen.module.stats.DataAggregationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/stats")
@Slf4j
public class StatsController {

    @Autowired
    private DataAggregationService dataAggregationService;

    @GetMapping("/dashboard")
    public Result<DataAggregationService.DashboardData> getDashboard() {
        return Result.success(dataAggregationService.getDashboardData(), "获取成功");
    }

    @GetMapping("/platform/{platform}")
    public Result<DataAggregationService.PlatformStats> getPlatformStats(@PathVariable String platform) {
        return Result.success(dataAggregationService.getPlatformStats(platform), "获取成功");
    }

    @GetMapping("/platform")
    public Result<List<DataAggregationService.PlatformStats>> getAllPlatformStats() {
        return Result.success(dataAggregationService.getPlatformStatsList(), "获取成功");
    }

    @GetMapping("/daily")
    public Result<Map<String, List<DataAggregationService.DailyStats>>> getDailyStats(
            @RequestParam(required = false) String platform,
            @RequestParam(defaultValue = "7") int days) {
        return Result.success(dataAggregationService.getDailyStats(platform, days), "获取成功");
    }

    @GetMapping("/top")
    public Result<List<com.contentgen.entity.Content>> getTopContents(
            @RequestParam(required = false) String platform,
            @RequestParam(defaultValue = "10") int limit,
            @RequestParam(defaultValue = "view") String sortBy) {
        return Result.success(dataAggregationService.getTopContents(platform, limit, sortBy), "获取成功");
    }

    @GetMapping("/revenue")
    public Result<Map<String, Object>> getRevenueStats() {
        return Result.success(dataAggregationService.getRevenueStats(), "获取成功");
    }

    @PostMapping("/refresh/{platform}")
    public Result<String> refreshStats(@PathVariable String platform) {
        dataAggregationService.asyncRefreshStats(platform);
        return Result.success("刷新任务已提交");
    }
}

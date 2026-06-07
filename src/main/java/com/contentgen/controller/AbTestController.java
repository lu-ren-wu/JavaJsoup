package com.contentgen.controller;

import com.contentgen.common.result.Result;
import com.contentgen.entity.AbTest;
import com.contentgen.module.analytics.ABTestService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/abtest")
public class AbTestController {

    @Autowired private ABTestService abTestService;

    @PostMapping
    public Result<AbTest> create(@RequestBody Map<String, Object> body) {
        String topic = (String) body.get("topic");
        String platform = (String) body.get("platform");
        String testType = (String) body.getOrDefault("testType", "TITLE");
        @SuppressWarnings("unchecked")
        List<String> variants = (List<String>) body.get("variants");
        String operator = (String) body.getOrDefault("operator", "admin");
        return Result.success(
                abTestService.createTest(topic, platform, testType, variants, operator),
                "创建成功");
    }

    @PostMapping("/{testId}/variants/{index}/record")
    public Result<String> recordData(@PathVariable String testId,
                                      @PathVariable int index,
                                      @RequestBody Map<String, Object> body) {
        int views = (int) body.getOrDefault("views", 0);
        int likes = (int) body.getOrDefault("likes", 0);
        int comments = (int) body.getOrDefault("comments", 0);
        double revenue = ((Number) body.getOrDefault("revenue", 0.0)).doubleValue();
        abTestService.recordVariantData(testId, index, views, likes, comments, revenue);
        return Result.success("记录成功");
    }

    @PostMapping("/{testId}/conclude")
    public Result<Map<String, Object>> conclude(@PathVariable String testId) {
        return Result.success(abTestService.concludeTest(testId), "已结束");
    }

    @GetMapping("/running")
    public Result<List<AbTest>> listRunning() {
        return Result.success(abTestService.listRunning(), "获取成功");
    }

    @GetMapping("/list")
    public Result<List<AbTest>> list() {
        return Result.success(abTestService.listAll(), "获取成功");
    }

    @GetMapping("/{testId}")
    public Result<AbTest> get(@PathVariable String testId) {
        return abTestService.getTest(testId)
                .map(t -> Result.success(t, "获取成功"))
                .orElse(Result.error("测试不存在"));
    }

    @GetMapping("/stats")
    public Result<Map<String, Long>> stats() {
        return Result.success(abTestService.getStats(), "获取成功");
    }
}

package com.contentgen.module.analytics;

import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * A/B 测试管理器。
 *
 * 同一个选题生成 2 个或多个不同版本（不同标题/风格/结构），
 * 分别发布到同一平台，追踪各自表现，找到最优方案。
 *
 * 使用场景示例：
 * - 标题 A/B：同一个内容，两个标题分别发布
 * - 风格 A/B：同一个主题，两个不同的写作风格
 * - 发布时间 A/B：同内容，不同时间发布
 */
@Slf4j
@Component
public class ABTestManager {

    private final Map<String, ABTest> tests = new ConcurrentHashMap<>();
    private final AtomicLong testIdCounter = new AtomicLong(0);

    /**
     * 创建一个 A/B 测试。
     */
    public ABTest createTest(String topic, String platform, List<String> variants) {
        String testId = "AB_" + testIdCounter.incrementAndGet();

        ABTest test = new ABTest();
        test.testId = testId;
        test.topic = topic;
        test.platform = platform;
        test.variants = new ArrayList<>();
        test.status = TestStatus.RUNNING;
        test.createdAt = LocalDateTime.now();

        for (int i = 0; i < variants.size(); i++) {
            Variant v = new Variant();
            v.name = "V" + (i + 1) + ": " + truncate(variants.get(i), 30);
            v.description = variants.get(i);
            v.contentId = null; // 创建后分配
            v.views = 0;
            v.likes = 0;
            v.comments = 0;
            v.revenue = 0;
            test.variants.add(v);
        }

        tests.put(testId, test);
        log.info("创建 A/B 测试: testId={}, topic='{}', variants={}", testId, topic, variants.size());
        return test;
    }

    /**
     * 记录某个版本的测试数据。
     */
    public void recordVariantData(String testId, int variantIndex, int views, int likes, int comments, double revenue) {
        ABTest test = tests.get(testId);
        if (test == null || variantIndex >= test.variants.size()) return;

        Variant v = test.variants.get(variantIndex);
        v.views += views;
        v.likes += likes;
        v.comments += comments;
        v.revenue += revenue;
        v.lastUpdate = LocalDateTime.now();
    }

    /**
     * 结束测试并返回结果（哪一版胜出）。
     */
    public ABTestResult concludeTest(String testId) {
        ABTest test = tests.get(testId);
        if (test == null) return null;

        test.status = TestStatus.CONCLUDED;
        test.concludedAt = LocalDateTime.now();

        ABTestResult result = new ABTestResult();
        result.testId = testId;
        result.topic = test.topic;
        result.platform = test.platform;
        result.duration = test.createdAt != null && test.concludedAt != null
                ? java.time.Duration.between(test.createdAt, test.concludedAt).toHours() + "h" : "N/A";

        // 找出胜出版本（综合评分）
        Variant winner = null;
        double bestScore = -1;
        for (Variant v : test.variants) {
            double score = v.views * 0.4 + v.likes * 5 + v.comments * 3 + v.revenue * 10;
            if (score > bestScore) {
                bestScore = score;
                winner = v;
            }
        }

        result.winner = winner != null ? winner.name : "无";
        result.winnerDescription = winner != null ? winner.description : "";
        result.variants = new ArrayList<>(test.variants);

        log.info("A/B 测试完成: testId={}, 胜出={}, 综合评分={}", testId, result.winner, String.format("%.0f", bestScore));
        return result;
    }

    /**
     * 获取所有进行中的测试。
     */
    public List<ABTest> getRunningTests() {
        List<ABTest> running = new ArrayList<>();
        for (ABTest test : tests.values()) {
            if (test.status == TestStatus.RUNNING) running.add(test);
        }
        return running;
    }

    private String truncate(String s, int max) {
        return s != null && s.length() > max ? s.substring(0, max) + "..." : s;
    }

    // ============================================================
    //  内部类
    // ============================================================

    public enum TestStatus { RUNNING, CONCLUDED }

    @Data
    public static class ABTest {
        private String testId;
        private String topic;
        private String platform;
        private List<Variant> variants;
        private TestStatus status;
        private LocalDateTime createdAt;
        private LocalDateTime concludedAt;
    }

    @Data
    public static class Variant {
        private String name;
        private String description;
        private Long contentId;
        private int views;
        private int likes;
        private int comments;
        private double revenue;
        private LocalDateTime lastUpdate;
    }

    @Data
    public static class ABTestResult {
        private String testId;
        private String topic;
        private String platform;
        private String duration;
        private String winner;
        private String winnerDescription;
        private List<Variant> variants;
    }
}

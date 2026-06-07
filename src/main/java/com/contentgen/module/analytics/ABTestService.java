package com.contentgen.module.analytics;

import com.contentgen.entity.AbTest;
import com.contentgen.entity.AbTestVariant;
import com.contentgen.repository.AbTestRepository;
import com.contentgen.repository.AbTestVariantRepository;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.PostConstruct;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

/**
 * A/B 测试服务（MySQL 持久化版）。
 */
@Slf4j
@Service
public class ABTestService {

    public static final String STATUS_RUNNING = "RUNNING";
    public static final String STATUS_CONCLUDED = "CONCLUDED";

    @Autowired private AbTestRepository testRepository;
    @Autowired private AbTestVariantRepository variantRepository;

    private final AtomicLong testIdCounter = new AtomicLong(0);

    @PostConstruct
    public void init() {
        Optional<Long> max = testRepository.findAll().stream()
                .map(t -> {
                    try { return Long.parseLong(t.getTestId().substring(3)); }
                    catch (Exception e) { return 0L; }
                })
                .max(Long::compare);
        if (max.isPresent()) testIdCounter.set(max.get());
        log.info("A/B 测试服务（持久化版）初始化完成, ID={}", testIdCounter.get());
    }

    @Transactional
    public AbTest createTest(String topic, String platform, String testType,
                            List<String> variants, String operator) {
        if (variants == null || variants.size() < 2) {
            throw new IllegalArgumentException("至少需要 2 个变体");
        }
        String testId = "AB_" + testIdCounter.incrementAndGet();
        AbTest test = new AbTest();
        test.setTestId(testId);
        test.setTopic(topic);
        test.setPlatform(platform);
        test.setTestType(testType != null ? testType : "TITLE");
        test.setStatus(STATUS_RUNNING);
        test.setOperator(operator);
        test = testRepository.save(test);

        List<AbTestVariant> variantList = new ArrayList<>();
        for (int i = 0; i < variants.size(); i++) {
            AbTestVariant v = new AbTestVariant();
            v.setTestId(testId);
            v.setVariantIndex(i);
            String desc = variants.get(i);
            v.setName("V" + (i + 1) + ": " + (desc.length() > 30 ? desc.substring(0, 30) : desc));
            v.setDescription(desc);
            v.setViews(0);
            v.setLikes(0);
            v.setComments(0);
            v.setRevenue(0.0);
            variantList.add(v);
        }
        variantRepository.saveAll(variantList);

        log.info("创建 A/B 测试: testId={}, topic='{}', variants={}",
                testId, topic, variants.size());
        return test;
    }

    @Transactional
    public void recordVariantData(String testId, int variantIndex,
                                   int views, int likes, int comments, double revenue) {
        variantRepository.incrementStats(testId, variantIndex, views, likes, comments, revenue);
    }

    @Transactional
    public Map<String, Object> concludeTest(String testId) {
        AbTest test = testRepository.findByTestId(testId)
                .orElseThrow(() -> new IllegalArgumentException("测试不存在"));
        if (STATUS_CONCLUDED.equals(test.getStatus())) {
            return toResult(test);
        }
        List<AbTestVariant> variants = variantRepository.findByTestId(testId);
        AbTestVariant winner = variants.stream()
                .max(Comparator.comparingDouble(AbTestVariant::getCompositeScore))
                .orElse(null);
        LocalDateTime now = LocalDateTime.now();
        testRepository.concludeTest(testId, now,
                winner != null ? winner.getVariantIndex() : null,
                winner != null ? winner.getCompositeScore() : null);
        log.info("A/B 测试完成: testId={}, winner=V{}", testId,
                winner != null ? winner.getVariantIndex() + 1 : "N/A");
        return toResult(testRepository.findByTestId(testId).orElseThrow());
    }

    public List<AbTest> listRunning() { return testRepository.findRunningTests(); }
    public List<AbTest> listAll() { return testRepository.findAll(); }
    public Optional<AbTest> getTest(String testId) { return testRepository.findByTestId(testId); }

    public Map<String, Long> getStats() {
        Map<String, Long> stats = new LinkedHashMap<>();
        stats.put("RUNNING", testRepository.findByStatus(STATUS_RUNNING).stream().count());
        stats.put("CONCLUDED", testRepository.findByStatus(STATUS_CONCLUDED).stream().count());
        return stats;
    }

    private Map<String, Object> toResult(AbTest test) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("testId", test.getTestId());
        r.put("topic", test.getTopic());
        r.put("platform", test.getPlatform());
        r.put("testType", test.getTestType());
        r.put("status", test.getStatus());
        r.put("createdAt", test.getCreatedAt());
        r.put("concludedAt", test.getConcludedAt());
        r.put("winnerIndex", test.getWinnerIndex());
        r.put("winnerScore", test.getWinnerScore());
        r.put("variants", variantRepository.findByTestId(test.getTestId()));
        return r;
    }
}

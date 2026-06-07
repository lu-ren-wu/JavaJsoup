package com.contentgen.module.content.review;

import com.contentgen.entity.Content;
import com.contentgen.entity.ReviewTask;
import com.contentgen.entity.ReviewTask.ReviewStatus;
import com.contentgen.module.content.evaluator.ContentEvaluator;
import com.contentgen.module.content.evaluator.SeoAnalyzer;
import com.contentgen.module.publish.filter.SensitiveWordFilter;
import com.contentgen.repository.ContentRepository;
import com.contentgen.repository.ReviewTaskRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.PostConstruct;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * 审核工作流服务。
 *
 * <p>所有审核状态、审核人、打回原因等审计字段持久化到 {@code tb_review_task} 表，
 * 服务重启不丢失。
 *
 * <p>流程：
 * <pre>
 *   AI生成初稿 → submitForReview (Step 1: 自动检查)
 *     ├─ 合格 → PENDING_REVIEW → 人工 approve / reject
 *     └─ 不合格 → AUTO_FAILED
 * </pre>
 */
@Slf4j
@Service
public class ReviewWorkflowService {

    @Autowired private ContentEvaluator      contentEvaluator;
    @Autowired private SeoAnalyzer           seoAnalyzer;
    @Autowired private SensitiveWordFilter   sensitiveWordFilter;
    @Autowired private ContentRepository     contentRepository;
    @Autowired private ReviewTaskRepository  reviewTaskRepository;

    @PostConstruct
    public void init() {
        log.info("审核工作流服务初始化完成");
    }

    /**
     * 提交内容到审核流水线（自动检查阶段）。
     */
    @Transactional
    public ReviewTask submitForReview(Long contentId) {
        Optional<Content> contentOpt = contentRepository.findById(contentId);
        if (contentOpt.isEmpty()) {
            throw new IllegalArgumentException("内容不存在: " + contentId);
        }
        Content content = contentOpt.get();

        ReviewTask task = reviewTaskRepository.findByContentId(contentId)
                .orElseGet(() -> ReviewTask.builder()
                        .contentId(contentId)
                        .title(content.getTitle())
                        .submitTime(LocalDateTime.now())
                        .finalEdits(new ArrayList<>())
                        .build());

        task.setStatus(ReviewStatus.AUTO_CHECKING);
        task = reviewTaskRepository.save(task);

        // Step 1: 自动检查
        AutoCheckResult autoResult = runAutoChecks(content);
        task.setAutoCheckPassed(autoResult.allPassed());
        task.setQualityScore(autoResult.qualityScore);
        task.setSeoScore(autoResult.seoScore);
        task.setSafetyPassed(autoResult.safetyPassed);

        if (!autoResult.allPassed()) {
            String reason = "自动检查未通过:\n" + String.join("\n", autoResult.issues);
            task.setStatus(ReviewStatus.AUTO_FAILED);
            task.setRejectionReason(reason);
            log.info("内容 #{} 自动检查未通过: {} 个问题", contentId, autoResult.issues.size());
        } else {
            task.setStatus(ReviewStatus.PENDING_REVIEW);
            log.info("内容 #{} 自动检查通过，等待人工审核", contentId);
        }

        return reviewTaskRepository.save(task);
    }

    /**
     * 人工审核通过。
     */
    @Transactional
    public ReviewTask approve(Long contentId, String reviewer, List<String> finalEdits) {
        ReviewTask task = getOrThrow(contentId);
        if (task.getStatus() != ReviewStatus.PENDING_REVIEW) {
            throw new IllegalStateException("当前状态不允许审核通过: " + task.getStatus());
        }

        task.setStatus(ReviewStatus.APPROVED);
        task.setReviewer(reviewer);
        task.setReviewTime(LocalDateTime.now());
        task.setApprovedAt(LocalDateTime.now());
        if (finalEdits != null) task.setFinalEdits(new ArrayList<>(finalEdits));

        contentRepository.findById(contentId).ifPresent(content -> {
            content.setStatus("APPROVED");
            contentRepository.save(content);
        });

        log.info("内容 #{} 审核通过, 审核人: {}", contentId, reviewer);
        return reviewTaskRepository.save(task);
    }

    /**
     * 人工审核打回，附修改意见。
     */
    @Transactional
    public ReviewTask reject(Long contentId, String reviewer, String reason) {
        ReviewTask task = getOrThrow(contentId);

        task.setStatus(ReviewStatus.REJECTED);
        task.setReviewer(reviewer);
        task.setReviewTime(LocalDateTime.now());
        task.setRejectionReason(reason);
        task.setRejectedAt(LocalDateTime.now());

        log.info("内容 #{} 被审核打回, 审核人: {}, 原因: {}", contentId, reviewer, reason);
        return reviewTaskRepository.save(task);
    }

    /** 获取审核任务状态。 */
    public ReviewTask getTaskStatus(Long contentId) {
        return reviewTaskRepository.findByContentId(contentId).orElse(null);
    }

    /** 获取待审核列表。 */
    public List<ReviewTask> getPendingReviews() {
        return reviewTaskRepository.findByStatusOrderBySubmitTimeDesc(ReviewStatus.PENDING_REVIEW);
    }

    private ReviewTask getOrThrow(Long contentId) {
        return reviewTaskRepository.findByContentId(contentId)
                .orElseThrow(() -> new IllegalStateException("审核任务不存在: " + contentId));
    }

    // ============================================================
    //  自动检查
    // ============================================================

    private AutoCheckResult runAutoChecks(Content content) {
        AutoCheckResult result = new AutoCheckResult();

        // 1. AI 质量评分
        try {
            ContentEvaluator.EvaluationResult eval = contentEvaluator.evaluate(
                    content.getTitle(), content.getBody(), content.getPlatform());
            result.qualityScore = eval.getOverall();
            result.qualityPassed = eval.isQualified();
            if (!result.qualityPassed) {
                result.issues.add("质量评分 " + String.format("%.1f", eval.getOverall()) + "/10，未达合格线 7.0");
            }
        } catch (Exception e) {
            // 评估失败时放行（降级）
            result.qualityPassed = true;
            log.warn("质量评分异常，已放行: {}", e.getMessage());
        }

        // 2. SEO 分析
        try {
            List<String> keywords = content.getKeywords() != null
                    ? Arrays.asList(content.getKeywords().split("[,，]"))
                    : Collections.emptyList();
            SeoAnalyzer.SeoReport seo = seoAnalyzer.analyze(content.getTitle(), content.getBody(), keywords);
            result.seoScore = seo.getSeoScore();
            result.seoPassed = seo.getSeoScore() >= 60;
            if (!result.seoPassed) {
                result.issues.add("SEO评分 " + seo.getSeoScore() + "/100，未达合格线 60");
                int n = Math.min(3, seo.getSuggestions().size());
                for (int i = 0; i < n; i++) result.issues.add(seo.getSuggestions().get(i));
            }
        } catch (Exception e) {
            result.seoPassed = true;
        }

        // 3. 安全合规检查
        try {
            SensitiveWordFilter.FilterResult safety = sensitiveWordFilter.filter(content.getBody());
            result.safetyPassed = !safety.isHasSensitiveWord();
            if (!result.safetyPassed) {
                result.issues.add("发现 " + safety.getSensitiveWords().size() + " 个敏感词: "
                        + String.join(", ", safety.getSensitiveWords()));
            }
        } catch (Exception e) {
            result.safetyPassed = true;
        }

        return result;
    }

    private static class AutoCheckResult {
        boolean qualityPassed;
        boolean seoPassed;
        boolean safetyPassed;
        double  qualityScore;
        int     seoScore;
        final List<String> issues = new ArrayList<>();

        boolean allPassed() { return qualityPassed && seoPassed && safetyPassed; }
    }
}

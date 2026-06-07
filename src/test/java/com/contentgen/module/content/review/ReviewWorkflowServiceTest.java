package com.contentgen.module.content.review;

import com.contentgen.entity.Content;
import com.contentgen.entity.ReviewTask;
import com.contentgen.entity.ReviewTask.ReviewStatus;
import com.contentgen.module.content.evaluator.ContentEvaluator;
import com.contentgen.module.content.evaluator.SeoAnalyzer;
import com.contentgen.module.publish.filter.SensitiveWordFilter;
import com.contentgen.repository.ContentRepository;
import com.contentgen.repository.ReviewTaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Arrays;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/**
 * {@link ReviewWorkflowService} 状态机单元测试。
 *
 * <p>用 Mockito mock 掉所有 repository / evaluator / filter，验证：
 * submit → approve / reject 的状态转换合法性。
 *
 * <p>本次重构把 in-memory Map 替换为 JPA 仓库后，状态机的正确性是回归测试最该守的门。
 */
class ReviewWorkflowServiceTest {

    private ContentRepository     contentRepo;
    private ReviewTaskRepository  reviewRepo;
    private ContentEvaluator      contentEvaluator;
    private SeoAnalyzer           seoAnalyzer;
    private SensitiveWordFilter   sensitiveWordFilter;
    private ReviewWorkflowService service;

    @BeforeEach
    void setUp() {
        contentRepo        = mock(ContentRepository.class);
        reviewRepo         = mock(ReviewTaskRepository.class);
        contentEvaluator   = mock(ContentEvaluator.class);
        seoAnalyzer        = mock(SeoAnalyzer.class);
        sensitiveWordFilter= mock(SensitiveWordFilter.class);
        service = new ReviewWorkflowService();
        org.springframework.test.util.ReflectionTestUtils.setField(service, "contentRepository", contentRepo);
        org.springframework.test.util.ReflectionTestUtils.setField(service, "reviewTaskRepository", reviewRepo);
        org.springframework.test.util.ReflectionTestUtils.setField(service, "contentEvaluator", contentEvaluator);
        org.springframework.test.util.ReflectionTestUtils.setField(service, "seoAnalyzer", seoAnalyzer);
        org.springframework.test.util.ReflectionTestUtils.setField(service, "sensitiveWordFilter", sensitiveWordFilter);
    }

    @Test
    void submit_passAllChecks_setsPendingReview() {
        Content c = Content.builder().id(1L).title("t").body("b").platform("zhihu").build();
        when(contentRepo.findById(1L)).thenReturn(Optional.of(c));
        when(reviewRepo.findByContentId(1L)).thenReturn(Optional.empty());
        // save 时回传自己
        when(reviewRepo.save(any(ReviewTask.class))).thenAnswer(inv -> inv.getArgument(0));

        // 三道检查全部 pass
        when(contentEvaluator.evaluate(any(), any(), any()))
                .thenReturn(eval(8.0, true));
        when(seoAnalyzer.analyze(any(), any(), any()))
                .thenReturn(seoReport(80, true, Arrays.asList()));
        when(sensitiveWordFilter.filter(any()))
                .thenReturn(safety(false, java.util.Collections.emptyList()));

        ReviewTask saved = service.submitForReview(1L);

        assertEquals(ReviewStatus.PENDING_REVIEW, saved.getStatus());
        assertTrue(saved.getAutoCheckPassed());
        assertEquals(8.0, saved.getQualityScore());
        assertEquals(80, saved.getSeoScore());
        assertTrue(saved.getSafetyPassed());
    }

    @Test
    void submit_qualityBelowThreshold_setsAutoFailed() {
        Content c = Content.builder().id(2L).title("t").body("b").platform("zhihu").build();
        when(contentRepo.findById(2L)).thenReturn(Optional.of(c));
        when(reviewRepo.findByContentId(2L)).thenReturn(Optional.empty());
        when(reviewRepo.save(any(ReviewTask.class))).thenAnswer(inv -> inv.getArgument(0));

        when(contentEvaluator.evaluate(any(), any(), any())).thenReturn(eval(5.0, false));
        when(seoAnalyzer.analyze(any(), any(), any())).thenReturn(seoReport(80, true, Arrays.asList()));
        when(sensitiveWordFilter.filter(any())).thenReturn(safety(false, Arrays.asList()));

        ReviewTask saved = service.submitForReview(2L);
        assertEquals(ReviewStatus.AUTO_FAILED, saved.getStatus());
        assertFalse(saved.getAutoCheckPassed());
        assertNotNull(saved.getRejectionReason());
        assertTrue(saved.getRejectionReason().contains("质量评分"));
    }

    @Test
    void approve_pendingReview_setsApprovedAndUpdatesContent() {
        ReviewTask task = ReviewTask.builder()
                .id(10L).contentId(3L).title("t")
                .status(ReviewStatus.PENDING_REVIEW).build();
        Content c = Content.builder().id(3L).title("t").body("b").build();
        when(reviewRepo.findByContentId(3L)).thenReturn(Optional.of(task));
        when(reviewRepo.save(any(ReviewTask.class))).thenAnswer(inv -> inv.getArgument(0));
        when(contentRepo.findById(3L)).thenReturn(Optional.of(c));

        ReviewTask result = service.approve(3L, "reviewerA", Arrays.asList("改了个标题"));

        assertEquals(ReviewStatus.APPROVED, result.getStatus());
        assertEquals("reviewerA", result.getReviewer());
        assertNotNull(result.getApprovedAt());

        ArgumentCaptor<Content> captor = ArgumentCaptor.forClass(Content.class);
        verify(contentRepo).save(captor.capture());
        assertEquals("APPROVED", captor.getValue().getStatus());
    }

    @Test
    void approve_nonPendingTask_throws() {
        ReviewTask task = ReviewTask.builder().contentId(4L).status(ReviewStatus.AUTO_FAILED).build();
        when(reviewRepo.findByContentId(4L)).thenReturn(Optional.of(task));

        assertThrows(IllegalStateException.class,
                () -> service.approve(4L, "reviewerA", null));
    }

    @Test
    void reject_setsRejectedAndRecordsReason() {
        ReviewTask task = ReviewTask.builder()
                .id(11L).contentId(5L).title("t")
                .status(ReviewStatus.PENDING_REVIEW).build();
        when(reviewRepo.findByContentId(5L)).thenReturn(Optional.of(task));
        when(reviewRepo.save(any(ReviewTask.class))).thenAnswer(inv -> inv.getArgument(0));

        ReviewTask result = service.reject(5L, "reviewerB", "标题党");

        assertEquals(ReviewStatus.REJECTED, result.getStatus());
        assertEquals("reviewerB", result.getReviewer());
        assertEquals("标题党", result.getRejectionReason());
        assertNotNull(result.getRejectedAt());
    }

    @Test
    void approve_unknownTask_throws() {
        when(reviewRepo.findByContentId(anyLong())).thenReturn(Optional.empty());
        assertThrows(IllegalStateException.class,
                () -> service.approve(99L, "anyone", null));
    }

    // ---------- helpers ----------

    private static ContentEvaluator.EvaluationResult eval(double score, boolean qualified) {
        ContentEvaluator.EvaluationResult r = new ContentEvaluator.EvaluationResult();
        r.setReadability(score);
        r.setLogic(score);
        r.setDensity(score);
        r.setOriginality(score);
        r.setPlatformFit(score);
        r.setQualified(qualified);
        r.setSummary("test");
        return r;
    }

    private static SeoAnalyzer.SeoReport seoReport(int score, boolean passed, java.util.List<String> suggestions) {
        SeoAnalyzer.SeoReport r = new SeoAnalyzer.SeoReport();
        r.setSeoScore(score);
        // suggestions 字段是 final，只能 addAll；passed 通过 score >= 60 推算
        r.getSuggestions().addAll(suggestions);
        return r;
    }

    private static SensitiveWordFilter.FilterResult safety(boolean hasSensitive, java.util.List<String> words) {
        SensitiveWordFilter.FilterResult r = new SensitiveWordFilter.FilterResult();
        r.setHasSensitiveWord(hasSensitive);
        r.setSensitiveWords(words);
        return r;
    }
}

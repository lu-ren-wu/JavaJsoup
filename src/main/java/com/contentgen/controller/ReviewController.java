package com.contentgen.controller;

import com.contentgen.common.result.Result;
import com.contentgen.entity.ReviewTask;
import com.contentgen.module.content.review.ReviewWorkflowService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 内容审核 API。
 *
 * AI 生成的内容必须经过审核流才能发布：
 *   自动检查 → 人工审核 → 定稿发布
 *
 * 异常由 {@code GlobalExceptionHandler} 统一捕获并返回 Result.error，
 * 不在 controller 重复 try-catch。
 */
@RestController
@RequestMapping("/review")
@Slf4j
public class ReviewController {

    @Autowired
    private ReviewWorkflowService reviewWorkflowService;

    @PostMapping("/submit/{contentId}")
    public Result<ReviewTask> submitForReview(@PathVariable Long contentId) {
        return Result.success(reviewWorkflowService.submitForReview(contentId), "提交审核成功");
    }

    @PostMapping("/{contentId}/approve")
    public Result<ReviewTask> approve(@PathVariable Long contentId,
                                      @RequestParam String reviewer) {
        return Result.success(
                reviewWorkflowService.approve(contentId, reviewer, null), "审核通过");
    }

    @PostMapping("/{contentId}/reject")
    public Result<ReviewTask> reject(@PathVariable Long contentId,
                                    @RequestParam String reviewer,
                                    @RequestParam String reason) {
        return Result.success(
                reviewWorkflowService.reject(contentId, reviewer, reason), "已打回");
    }

    @GetMapping("/pending")
    public Result<List<ReviewTask>> getPendingReviews() {
        return Result.success(reviewWorkflowService.getPendingReviews(), "获取成功");
    }

    @GetMapping("/status/{contentId}")
    public Result<ReviewTask> getReviewStatus(@PathVariable Long contentId) {
        ReviewTask task = reviewWorkflowService.getTaskStatus(contentId);
        return task != null
                ? Result.success(task, "获取成功")
                : Result.error("该内容尚未提交审核");
    }
}

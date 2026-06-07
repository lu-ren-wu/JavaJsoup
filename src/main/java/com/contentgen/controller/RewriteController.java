package com.contentgen.controller;

import com.contentgen.common.result.Result;
import com.contentgen.entity.RewriteHistory;
import com.contentgen.module.aigener.service.RewriteService;
import com.contentgen.repository.RewriteHistoryRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/rewrite")
public class RewriteController {

    @Autowired private RewriteService rewriteService;
    @Autowired private RewriteHistoryRepository historyRepository;

    @PostMapping
    public Result<RewriteService.RewriteResult> rewrite(@RequestBody Map<String, Object> body) {
        Long contentId = ((Number) body.get("contentId")).longValue();
        String type = (String) body.getOrDefault("type", "REWRITE");
        String feedback = (String) body.get("feedback");
        String operator = (String) body.getOrDefault("operator", "admin");
        if (feedback == null || feedback.isBlank()) {
            return Result.error("feedback 反馈意见不能为空");
        }
        RewriteService.RewriteResult result =
                rewriteService.rewrite(contentId, type, feedback, operator);
        return result.isSuccess()
                ? Result.success(result, "重写成功")
                : Result.error(result.getErrorMessage() != null ? result.getErrorMessage() : "重写未达标");
    }

    @PostMapping("/regenerate/{contentId}")
    public Result<RewriteService.RewriteResult> regenerate(@PathVariable Long contentId,
                                                            @RequestBody(required = false) Map<String, Object> body) {
        String type = body != null ? (String) body.getOrDefault("type", "REWRITE") : "REWRITE";
        return Result.success(rewriteService.rewrite(contentId, type,
                "重新生成一版，要求保持主题但表达、角度、案例可有差异", "admin"), "已重新生成");
    }

    @GetMapping("/history/{contentId}")
    public Result<List<RewriteHistory>> history(@PathVariable Long contentId) {
        return Result.success(historyRepository.findByContentIdOrderByCreatedAtDesc(contentId), "获取成功");
    }
}

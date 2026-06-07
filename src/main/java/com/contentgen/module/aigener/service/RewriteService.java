package com.contentgen.module.aigener.service;

import com.contentgen.entity.Content;
import com.contentgen.entity.RewriteHistory;
import com.contentgen.module.aigener.gateway.ModelRouter;
import com.contentgen.module.content.evaluator.ContentEvaluator;
import com.contentgen.module.content.evaluator.SeoAnalyzer;
import com.contentgen.module.content.evaluator.SafetyChecker;
import com.contentgen.repository.ContentRepository;
import com.contentgen.repository.RewriteHistoryRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * AI 自动重写服务。
 * 4 种模式：REWRITE / EXPAND / SHORTEN / POLISH
 */
@Slf4j
@Service
public class RewriteService {

    public enum RewriteType {
        REWRITE, EXPAND, SHORTEN, POLISH
    }

    @Autowired private ModelRouter modelRouter;
    @Autowired private ContentRepository contentRepository;
    @Autowired private RewriteHistoryRepository historyRepository;
    @Autowired private ContentEvaluator contentEvaluator;
    @Autowired private SeoAnalyzer seoAnalyzer;
    @Autowired private SafetyChecker safetyChecker;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private com.contentgen.service.DynamicConfigService dynamicConfigService;

    // ---- 动态配置读取 ----
    private double passThreshold() {
        return dynamicConfigService.getDouble("quality.evaluation.min-score", 7.0);
    }

    @Transactional
    public RewriteResult rewrite(Long contentId, String typeStr, String feedback, String operator) {
        long start = System.currentTimeMillis();
        RewriteType type;
        try { type = RewriteType.valueOf(typeStr); }
        catch (Exception e) { type = RewriteType.REWRITE; }

        Content content = contentRepository.findById(contentId)
                .orElseThrow(() -> new IllegalArgumentException("内容不存在"));

        RewriteHistory history = new RewriteHistory();
        history.setContentId(content.getId());
        history.setRewriteType(type.name());
        history.setFeedback(truncate(feedback, 2000));
        history.setOldTitle(content.getTitle());
        history.setOldBody(content.getBody());
        history.setOperator(operator != null ? operator : "admin");
        history = historyRepository.save(history);

        RewriteResult result = new RewriteResult();
        result.setType(type.name());
        result.setOldTitle(content.getTitle());
        result.setOldBody(content.getBody());

        try {
            String prompt = buildPrompt(content, feedback, type);
            Map<String, Object> modelParams = new HashMap<>();
            modelParams.put("priority", ModelRouter.TaskPriority.HIGH);
            modelParams.put("temperature", 0.75);
            modelParams.put("max_tokens", 3000);
            modelParams.put("system", "你是一位资深内容编辑，擅长根据反馈精准修改文本。");

            String raw = modelRouter.route(prompt, modelParams);
            if (raw == null || raw.isEmpty()) throw new RuntimeException("AI 返回为空");

            Payload p = parsePayload(raw, content.getTitle(), content.getBody());
            result.setNewTitle(p.title);
            result.setNewBody(p.body);
            result.setChanges(p.changes);

            runQualityChecks(content, p, result);

            history.setNewTitle(p.title);
            history.setNewBody(p.body);
            history.setQualityScore(result.getQualityScore());
            history.setSeoScore(result.getSeoScore());
            history.setSafetyPassed(result.getSafetyPassed());
            history.setChanges(toJson(p.changes));
            history.setDurationMs(System.currentTimeMillis() - start);

            if (Boolean.TRUE.equals(result.getQualified())) {
                content.setTitle(p.title);
                content.setBody(p.body);
                content.setStatus("DRAFT");
                content.setUpdatedAt(LocalDateTime.now());
                contentRepository.save(content);
                history.setStatus("SUCCESS");
                history.setQualified(true);
                result.setSuccess(true);
                result.setMessage("重写成功，质量 " + String.format("%.1f", result.getQualityScore()) + "/10");
                log.info("[Rewrite] 落库成功: contentId={}, quality={}", content.getId(), result.getQualityScore());
            } else {
                history.setStatus("FAILED");
                history.setQualified(false);
                result.setSuccess(false);
                result.setMessage(String.format("重写后质量仍不达标 (%.1f/10 < %.1f)，保留原文", result.getQualityScore(), passThreshold()));
                log.warn("[Rewrite] 质量不达标: contentId={}, quality={}", content.getId(), result.getQualityScore());
            }
            historyRepository.save(history);
            result.setHistoryId(history.getId());
            result.setDurationMs(System.currentTimeMillis() - start);
            return result;

        } catch (Exception e) {
            log.error("[Rewrite] 异常", e);
            history.setStatus("FAILED");
            history.setErrorMessage(truncate(e.getMessage(), 2000));
            history.setDurationMs(System.currentTimeMillis() - start);
            historyRepository.save(history);
            result.setSuccess(false);
            result.setErrorMessage(e.getMessage());
            result.setDurationMs(System.currentTimeMillis() - start);
            result.setHistoryId(history.getId());
            return result;
        }
    }

    private String buildPrompt(Content content, String feedback, RewriteType type) {
        String task;
        switch (type) {
            case REWRITE: task = "根据反馈意见对原文进行精准修改，重点解决反馈中提到的问题"; break;
            case EXPAND: task = "在原文基础上扩写：增加深度论述、补充案例/数据、丰富段落细节"; break;
            case SHORTEN: task = "在保留核心观点的前提下缩写：删除冗余、合并段落、提炼要点"; break;
            case POLISH: task = "润色原文：优化表达、修复语病、提升文采，不改变原意和结构"; break;
            default: task = "请优化内容";
        }
        return String.format(
                "你是一位资深内容编辑。请%s。\n\n" +
                "## 原始内容\n" +
                "标题：%s\n" +
                "平台：%s\n" +
                "关键词：%s\n" +
                "字数：%d\n" +
                "正文：\n%s\n\n" +
                "## 修改反馈\n" +
                "%s\n\n" +
                "## 输出要求\n" +
                "严格按以下 JSON 格式输出（不要其他任何文字）：\n" +
                "```json\n" +
                "{\"title\": \"新标题\", \"body\": \"完整新正文\", \"changes\": [\"修改点1\", \"修改点2\"]}\n" +
                "```\n",
                task, content.getTitle(),
                content.getPlatform() != null ? content.getPlatform() : "通用",
                content.getKeywords() != null ? content.getKeywords() : "",
                content.getBody() != null ? content.getBody().length() : 0,
                content.getBody(),
                feedback != null ? feedback : "（无）"
        );
    }

    private Payload parsePayload(String raw, String fallbackTitle, String fallbackBody) {
        try {
            String cleaned = raw.replaceAll("```json\\s*", "").replaceAll("```\\s*", "").trim();
            int s = cleaned.indexOf('{');
            int e = cleaned.lastIndexOf('}');
            if (s < 0 || e <= s) throw new IllegalArgumentException("未找到 JSON");
            Map<String, Object> map = objectMapper.readValue(cleaned.substring(s, e + 1), new TypeReference<Map<String, Object>>() {});
            Payload p = new Payload();
            p.title = (String) map.getOrDefault("title", fallbackTitle);
            p.body = (String) map.getOrDefault("body", fallbackBody);
            @SuppressWarnings("unchecked")
            List<String> changes = (List<String>) map.get("changes");
            p.changes = changes != null ? changes : new ArrayList<>();
            return p;
        } catch (Exception e) {
            log.warn("[Rewrite] 解析 AI 返回失败: {}", e.getMessage());
            Payload p = new Payload();
            p.title = fallbackTitle;
            p.body = raw;
            p.changes = List.of("AI 返回格式异常，已降级");
            return p;
        }
    }

    private void runQualityChecks(Content content, Payload payload, RewriteResult result) {
        try {
            ContentEvaluator.EvaluationResult eval = contentEvaluator.evaluate(
                    payload.title, payload.body, content.getPlatform());
            result.setQualityScore(eval.getOverall());
        } catch (Exception e) {
            result.setQualityScore(0.0);
        }
        try {
            List<String> kws = content.getKeywords() != null
                    ? Arrays.asList(content.getKeywords().split("[,，]"))
                    : Collections.emptyList();
            SeoAnalyzer.SeoReport seo = seoAnalyzer.analyze(payload.title, payload.body, kws);
            result.setSeoScore(seo.getSeoScore());
        } catch (Exception e) {
            result.setSeoScore(0);
        }
        try {
            SafetyChecker.SafetyReport safety = safetyChecker.check(payload.title, payload.body);
            result.setSafetyPassed(safety.isPassed());
        } catch (Exception e) {
            result.setSafetyPassed(true);
        }
        boolean qualityOk = result.getQualityScore() != null && result.getQualityScore() >= passThreshold();
        boolean seoOk = result.getSeoScore() == null || result.getSeoScore() >= 60;
        boolean safetyOk = Boolean.TRUE.equals(result.getSafetyPassed());
        result.setQualified(qualityOk && seoOk && safetyOk);
    }

    private String truncate(String s, int max) {
        return s != null && s.length() > max ? s.substring(0, max) : s;
    }

    private String toJson(Object o) {
        if (o == null) return null;
        try { return objectMapper.writeValueAsString(o); }
        catch (Exception e) { return o.toString(); }
    }

    private static class Payload {
        String title;
        String body;
        List<String> changes;
    }

    @Data
    public static class RewriteResult {
        private boolean success;
        private String type;
        private String oldTitle;
        private String oldBody;
        private String newTitle;
        private String newBody;
        private List<String> changes = new ArrayList<>();
        private Double qualityScore;
        private Integer seoScore;
        private Boolean safetyPassed;
        private Boolean qualified;
        private String message;
        private String errorMessage;
        private Long durationMs;
        private Long historyId;
    }
}

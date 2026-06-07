package com.contentgen.module.content.evaluator;

import com.contentgen.module.aigener.gateway.AiGateway;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * AI 内容质量评估器（LLM as Judge）。
 *
 * 使用 DeepSeek 对生成的内容进行多维度评分，确保输出质量。
 * 这是与"内容农场"最本质的区别——不追求数量，追求质量。
 *
 * 评估维度：
 * - 可读性 (0-10)：语言流畅度、表达清晰度
 * - 逻辑性 (0-10)：结构合理性、论证充分性
 * - 信息密度 (0-10)：内容的"干货"程度
 * - 原创性 (0-10)：与公开内容的差异化程度
 * - 平台适配度 (0-10)：是否符合目标平台的调性
 */
@Slf4j
@Component
public class ContentEvaluator {

    @Autowired(required = false)
    @Qualifier("deepSeekAdapter")
    private AiGateway deepSeekGateway;

    private final ObjectMapper objectMapper = new ObjectMapper();

    /** 质量合格线（低于此分数需打回修改或重新生成） */
    private static final double PASS_THRESHOLD = 7.0;

    /**
     * 对内容进行多维度质量评分。
     */
    public EvaluationResult evaluate(String title, String content, String platform) {
        long start = System.currentTimeMillis();

        try {
            AiGateway gateway = getGateway();
            if (gateway == null) {
                // 降级：返回基本评分
                return basicEvaluation(title, content, platform);
            }

            String prompt = buildEvaluationPrompt(title, content, platform);
            Map<String, Object> params = new HashMap<>();
            params.put("temperature", 0.2);  // 低温度保持一致性
            params.put("max_tokens", 1000);

            String result = gateway.generate(prompt, params);
            EvaluationResult eval = parseEvaluation(result);

            if (eval != null) {
                eval.evaluationTime = System.currentTimeMillis() - start;
                log.info("内容评估完成: title='{}', 综合={}/10, 耗时={}ms",
                        truncate(title, 20), eval.getOverall(), eval.evaluationTime);
                return eval;
            }
        } catch (Exception e) {
            log.warn("AI评估失败，使用基本评估: {}", e.getMessage());
        }

        return basicEvaluation(title, content, platform);
    }

    /**
     * 快捷检查：是否通过质量门槛。
     */
    public boolean isQualified(String title, String content, String platform) {
        EvaluationResult result = evaluate(title, content, platform);
        return result.getOverall() >= PASS_THRESHOLD;
    }

    /**
     * 获取改进建议（如果质量不达标）。
     */
    public List<String> getImprovementSuggestions(String title, String content, String platform) {
        try {
            AiGateway gateway = getGateway();
            if (gateway == null) return Collections.emptyList();

            String prompt = "作为内容编辑，请分析以下内容的不足之处并给出3-5条具体改进建议。\n\n"
                    + "标题：" + title + "\n"
                    + "平台：" + platform + "\n"
                    + "内容：" + truncate(content, 1000) + "\n\n"
                    + "输出JSON数组：[\"建议1\", \"建议2\", ...]\n只输出JSON，不要其他文字。";

            Map<String, Object> params = new HashMap<>();
            params.put("temperature", 0.3);
            params.put("max_tokens", 800);

            String result = gateway.generate(prompt, params);
            String json = extractJsonArray(result);
            if (json != null) {
                return objectMapper.readValue(json, new TypeReference<List<String>>() {});
            }
        } catch (Exception e) {
            log.debug("获取改进建议失败: {}", e.getMessage());
        }
        return Collections.emptyList();
    }

    // ============================================================
    //  Prompt 与评分
    // ============================================================

    private String buildEvaluationPrompt(String title, String content, String platform) {
        return "你是一位资深内容编辑，请对以下内容进行多维度评分（0-10分）。\n\n"
                + "标题：" + title + "\n"
                + "目标平台：" + (platform != null ? platform : "通用") + "\n"
                + "内容：\n" + truncate(content, 1500) + "\n\n"
                + "评分维度：\n"
                + "1. readability（可读性）：语言是否流畅、易于理解\n"
                + "2. logic（逻辑性）：结构是否清晰、论证是否充分\n"
                + "3. density（信息密度）：内容是否有足够的干货\n"
                + "4. originality（原创性）：观点是否有独特见解\n"
                + "5. platformFit（平台适配度）：是否符合目标平台调性\n\n"
                + "输出格式(JSON)：\n"
                + "{\n"
                + "  \"readability\": 8.5,\n"
                + "  \"logic\": 7.5,\n"
                + "  \"density\": 8.0,\n"
                + "  \"originality\": 7.0,\n"
                + "  \"platformFit\": 9.0,\n"
                + "  \"summary\": \"一句话评价\"\n"
                + "}\n\n"
                + "只输出JSON，不要其他文字。";
    }

    EvaluationResult parseEvaluation(String text) {
        String json = extractJsonObject(text);
        if (json == null) return null;

        try {
            Map<String, Object> map = objectMapper.readValue(json,
                    new TypeReference<Map<String, Object>>() {});

            EvaluationResult result = new EvaluationResult();
            result.readability = getDouble(map, "readability");
            result.logic = getDouble(map, "logic");
            result.density = getDouble(map, "density");
            result.originality = getDouble(map, "originality");
            result.platformFit = getDouble(map, "platformFit");
            result.summary = getString(map, "summary");
            result.qualified = result.getOverall() >= PASS_THRESHOLD;
            return result;

        } catch (Exception e) {
            log.warn("解析评估结果失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 降级评估：基于文本统计的基本评分。
     */
    private EvaluationResult basicEvaluation(String title, String content, String platform) {
        EvaluationResult result = new EvaluationResult();

        if (content == null || content.isEmpty()) {
            result.readability = 0;
            result.logic = 0;
            result.density = 0;
            result.originality = 5;
            result.platformFit = 5;
            result.summary = "内容为空";
            result.qualified = false;
            return result;
        }

        int len = content.length();
        int sentences = content.split("[。！？.!?]").length;
        double avgSentenceLen = sentences > 0 ? (double) len / sentences : 0;

        // 可读性：太短不行,太长也不行
        result.readability = clamp(len < 200 ? 4.0 : len > 5000 ? 6.0 : 7.5, 0, 10);
        // 逻辑性：看段落数量
        result.logic = clamp(content.split("\n\n").length >= 3 ? 7.0 : 5.0, 0, 10);
        // 信息密度：看长度
        result.density = clamp(len / 500.0, 0, 10);
        // 原创性：无法判断，给中值
        result.originality = 6.0;
        // 平台适配：无法判断，给中值
        result.platformFit = platform != null ? 7.0 : 5.0;
        result.summary = "基于基本统计的评估（AI评估不可用时）";
        result.qualified = result.getOverall() >= PASS_THRESHOLD;

        return result;
    }

    // ============================================================
    //  工具
    // ============================================================

    private double clamp(double val, double min, double max) {
        return Math.max(min, Math.min(max, val));
    }

    private String extractJsonArray(String text) {
        if (text == null) return null;
        int s = text.indexOf('['), e = text.lastIndexOf(']');
        return (s >= 0 && e > s) ? text.substring(s, e + 1) : null;
    }

    private String extractJsonObject(String text) {
        if (text == null) return null;
        // 清理 ```json 包裹
        text = text.replaceAll("```json\\s*", "").replaceAll("```\\s*", "");
        int s = text.indexOf('{'), e = text.lastIndexOf('}');
        return (s >= 0 && e > s) ? text.substring(s, e + 1) : null;
    }

    private double getDouble(Map<String, Object> map, String key) {
        Object v = map.get(key);
        if (v instanceof Number) return ((Number) v).doubleValue();
        if (v instanceof String) {
            try { return Double.parseDouble((String) v); } catch (NumberFormatException ignored) {}
        }
        return 5.0;
    }

    private String getString(Map<String, Object> map, String key) {
        Object v = map.get(key);
        return v != null ? v.toString() : null;
    }

    private String truncate(String s, int max) {
        return s != null && s.length() > max ? s.substring(0, max) + "..." : s;
    }

    private AiGateway getGateway() {
        return deepSeekGateway;
    }

    // ============================================================
    //  结果类
    // ============================================================

    @Data
    public static class EvaluationResult {
        private double readability;
        private double logic;
        private double density;
        private double originality;
        private double platformFit;
        private String summary;
        private boolean qualified;
        private long evaluationTime;

        /** 综合评分（加权平均） */
        public double getOverall() {
            return (readability * 0.25
                    + logic * 0.20
                    + density * 0.20
                    + originality * 0.20
                    + platformFit * 0.15);
        }

        public String getFormattedScore() {
            return String.format("%.1f/10", getOverall());
        }

        public Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("readability", String.format("%.1f", readability));
            m.put("logic", String.format("%.1f", logic));
            m.put("density", String.format("%.1f", density));
            m.put("originality", String.format("%.1f", originality));
            m.put("platformFit", String.format("%.1f", platformFit));
            m.put("overall", getFormattedScore());
            m.put("summary", summary);
            m.put("qualified", qualified);
            return m;
        }

        public double getReadability() { return readability; }
        public double getLogic() { return logic; }
        public double getDensity() { return density; }
        public double getOriginality() { return originality; }
        public double getPlatformFit() { return platformFit; }
        public String getSummary() { return summary; }
        public boolean isQualified() { return qualified; }
        public long getEvaluationTime() { return evaluationTime; }
    }
}

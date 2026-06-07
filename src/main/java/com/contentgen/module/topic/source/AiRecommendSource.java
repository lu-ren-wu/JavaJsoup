package com.contentgen.module.topic.source;

import com.contentgen.module.aigener.gateway.AiGateway;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * AI 选题推荐来源。
 *
 * 根据历史内容表现、当前热点趋势，用 DeepSeek 推荐下一批选题。
 * 这是旧版"爬虫"的合规替代方案——不抓取平台数据，
 * 而是让 AI 根据公开信息和创作规律推荐方向。
 */
@Slf4j
@Component
public class AiRecommendSource implements TopicSource {

    @Autowired(required = false)
    @Qualifier("deepSeekAdapter")
    private AiGateway deepSeekGateway;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public String getSourceType() {
        return "AI_RECOMMEND";
    }

    @Override
    public List<TopicSuggestion> getSuggestions(int count) {
        try {
            AiGateway gateway = getGateway();
            if (gateway == null) return Collections.emptyList();

            String prompt = buildRecommendPrompt(count);
            Map<String, Object> params = new HashMap<>();
            params.put("temperature", 0.6);
            params.put("max_tokens", 2000);

            String result = gateway.generate(prompt, params);
            return parseSuggestions(result);

        } catch (Exception e) {
            log.warn("AI选题推荐失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    @Override
    public boolean isAvailable() {
        try {
            return getGateway() != null;
        } catch (Exception e) {
            return false;
        }
    }

    private String buildRecommendPrompt(int count) {
        return "你是一个内容运营顾问。请推荐" + count + "个当前适合创作的热门选题方向。\n\n" +
                "要求：\n" +
                "1. 每个选题包含：标题、适合的平台、3-5个写作角度、3-5个关键词\n" +
                "2. 选题应覆盖不同领域（科技、生活、职场、教育等）\n" +
                "3. 输出格式为JSON数组，如：\n" +
                "[\n" +
                "  {\n" +
                "    \"title\": \"选题标题\",\n" +
                "    \"description\": \"选题背景说明\",\n" +
                "    \"suggestedPlatform\": \"微信公众号\",\n" +
                "    \"suggestedAngles\": [\"角度1\", \"角度2\"],\n" +
                "    \"keywords\": [\"关键词1\", \"关键词2\"],\n" +
                "    \"heatScore\": 85\n" +
                "  }\n" +
                "]\n\n" +
                "只输出JSON数组，不要其他文字。";
    }

    private List<TopicSuggestion> parseSuggestions(String jsonText) {
        String json = extractJsonArray(jsonText);
        if (json == null) return Collections.emptyList();

        try {
            List<Map<String, Object>> items = objectMapper.readValue(json,
                    new TypeReference<List<Map<String, Object>>>() {});

            return items.stream().map(item -> {
                TopicSuggestion s = new TopicSuggestion();
                s.setTitle(getString(item, "title"));
                s.setDescription(getString(item, "description"));
                s.setSuggestedPlatform(getString(item, "suggestedPlatform"));
                s.setSuggestedAngles(getList(item, "suggestedAngles"));
                s.setKeywords(getList(item, "keywords"));
                s.setHeatScore(getInt(item, "heatScore", 50));
                s.setSourceType("AI_RECOMMEND");
                return s;
            }).filter(s -> s.getTitle() != null && !s.getTitle().isEmpty())
             .collect(Collectors.toList());

        } catch (Exception e) {
            log.warn("解析AI推荐结果失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    private String extractJsonArray(String text) {
        if (text == null) return null;
        int start = text.indexOf('[');
        int end = text.lastIndexOf(']');
        return (start >= 0 && end > start) ? text.substring(start, end + 1) : null;
    }

    private String getString(Map<String, Object> map, String key) {
        Object v = map.get(key);
        return v != null ? v.toString() : null;
    }

    @SuppressWarnings("unchecked")
    private List<String> getList(Map<String, Object> map, String key) {
        Object v = map.get(key);
        return v instanceof List ? (List<String>) v : Collections.emptyList();
    }

    private int getInt(Map<String, Object> map, String key, int def) {
        Object v = map.get(key);
        if (v instanceof Number) return ((Number) v).intValue();
        return def;
    }

    private AiGateway getGateway() {
        return deepSeekGateway;
    }
}

package com.contentgen.module.aigener.service;

import com.contentgen.entity.Content;
import com.contentgen.module.aigener.gateway.AiGateway;
import com.contentgen.module.aigener.gateway.ModelRouter;
import com.contentgen.module.aigener.prompt.PromptTemplate;
import com.contentgen.repository.ContentRepository;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * AI 内容生成服务。
 * 修复点：加了 platform 白名单校验，
 * 防止前端把整段 prompt 文本当 platform 传过来。
 */
@Service
@Slf4j
public class ContentGeneratorService {

    private static final double SIMILARITY_THRESHOLD = 0.9;
    private static final String CACHE_PREFIX = "contentgen:cache:";
    private static final long CACHE_EXPIRE_HOURS = 24;

    /** 合法平台白名单（与 PublishAdapter 一一对应） */
    private static final Set<String> VALID_PLATFORMS = Set.of(
            "xiaohongshu", "zhihu", "weibo", "toutiao", "baijia",
            "wechat", "douyin", "kuaishou", "bilibili", "general"
    );

    @Autowired
    private ModelRouter modelRouter;

    @Autowired
    private PromptTemplate promptTemplate;

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    @Autowired
    private ContentRepository contentRepository;

    public GenerateResult generate(String keyword, String platform) {
        return generate(keyword, platform, new HashMap<>());
    }

    public GenerateResult generate(String keyword, String platform, Map<String, Object> extraParams) {
        String safePlatform = validatePlatform(platform);
        log.info("开始生成文案: keyword={}, platform={}", keyword, safePlatform);

        String cacheKey = CACHE_PREFIX + safePlatform + ":" + hashKeyword(keyword);
        String cached = getCachedContent(cacheKey);
        if (cached != null && shouldUseCache(keyword, cached)) {
            log.info("命中缓存，直接返回");
            return buildResult(cached, keyword, safePlatform, true);
        }

        Map<String, Object> params = buildParams(keyword, safePlatform, extraParams);
        String prompt = promptTemplate.buildPrompt(safePlatform, paramsToVariables(params));
        String content = callAi(prompt, safePlatform, extraParams);

        if (content != null && !content.isEmpty()) {
            cacheContent(cacheKey, content);
            saveGeneratedContent(keyword, content, safePlatform);
        }

        return buildResult(content, keyword, safePlatform, false);
    }

    public GenerateResult generateWithTemplate(String keyword, String templateName, String platform) {
        if (!promptTemplate.isValidTemplate(templateName)) {
            throw new IllegalArgumentException(
                "非法模板名: '" + templateName + "', 合法值: " + promptTemplate.getTemplateNames());
        }
        String safePlatform = validatePlatform(platform);
        log.info("使用模板 {} 生成: keyword={}, platform={}", templateName, keyword, safePlatform);

        Map<String, Object> params = new HashMap<>();
        params.put("topic", keyword);
        params.put("keywords", keyword);

        String prompt = promptTemplate.buildPrompt(templateName, paramsToVariables(params));
        String content = callAi(prompt, safePlatform, new HashMap<>());

        if (content != null && !content.isEmpty()) {
            saveGeneratedContent(keyword, content, safePlatform);
        }

        return buildResult(content, keyword, safePlatform, false);
    }

    @Deprecated
    public GenerateResult generateWithTemplate(String keyword, String templateName) {
        if (!promptTemplate.isValidTemplate(templateName)) {
            throw new IllegalArgumentException("非法模板名: " + templateName);
        }
        return generateWithTemplate(keyword, templateName, templateName);
    }

    /**
     * 校验 + 清洗 platform。
     */
    private String validatePlatform(String platform) {
        if (platform == null || platform.isBlank()) {
            throw new IllegalArgumentException("platform 不能为空");
        }
        if (platform.length() > 50) {
            log.warn("platform 字段超长({} 字符)，疑似被误传为 prompt 文本: {}...",
                    platform.length(), platform.substring(0, Math.min(50, platform.length())));
            throw new IllegalArgumentException(
                "platform 长度超限(" + platform.length() + " > 50)，请使用合法平台名: " + VALID_PLATFORMS);
        }
        if (!VALID_PLATFORMS.contains(platform)) {
            log.warn("未知 platform: {}, 降级为 'general'", platform);
            return "general";
        }
        return platform;
    }

    private Map<String, Object> buildParams(String keyword, String platform, Map<String, Object> extraParams) {
        Map<String, Object> params = new HashMap<>();
        params.put("topic", keyword);
        params.put("keywords", keyword);
        params.put("platform", platform);
        if (extraParams != null) params.putAll(extraParams);
        return params;
    }

    private Map<String, String> paramsToVariables(Map<String, Object> params) {
        Map<String, String> variables = new HashMap<>();
        params.forEach((k, v) -> variables.put(k, String.valueOf(v)));
        return variables;
    }

    private String callAi(String prompt, String platform, Map<String, Object> extraParams) {
        Map<String, Object> modelParams = new HashMap<>();
        modelParams.put("priority", ModelRouter.TaskPriority.MEDIUM);
        modelParams.put("taskType", extraParams != null ? extraParams.getOrDefault("taskType", "general") : "general");
        modelParams.put("system", getSystemPrompt(platform));
        return modelRouter.route(prompt, modelParams);
    }

    private GenerateResult buildResult(String content, String keyword, String platform, boolean fromCache) {
        GenerateResult r = new GenerateResult();
        r.setContent(content);
        r.setFromCache(fromCache);
        r.setKeyword(keyword);
        r.setPlatform(platform);
        return r;
    }

    private String getSystemPrompt(String platform) {
        if (platform == null) return "你是一个专业的内容创作者。";
        switch (platform) {
            case "xiaohongshu": return "你是一个专业的小红书文案创作者，擅长写种草笔记，语言生动有趣。";
            case "zhihu":       return "你是一个专业的知乎回答者，擅长深度分析和结构化表达。";
            case "weibo":       return "你是一个专业的微博博主，擅长写简短有力的热门微博。";
            case "toutiao":     return "你是一个专业的资讯编辑，擅长写新闻资讯类内容。";
            case "baijia":      return "你是一个专业的自媒体作者，擅长写百家号文章。";
            case "wechat":      return "你是一个专业的公众号作者，擅长写深度长文。";
            default:            return "你是一个专业的内容创作者。";
        }
    }

    private void saveGeneratedContent(String keyword, String content, String platform) {
        try {
            Content entity = Content.builder()
                    .title(keyword)
                    .body(content)
                    .platform(platform)
                    .keywords(keyword)
                    .status("generated")
                    .build();
            entity = contentRepository.save(entity);
            log.info("生成内容已保存: id={}, keyword={}, platform={}", entity.getId(), keyword, platform);
        } catch (Exception e) {
            log.error("保存生成内容到数据库失败: {}", e.getMessage(), e);
        }
    }

    private String hashKeyword(String keyword) {
        return String.valueOf(keyword.hashCode());
    }

    private String getCachedContent(String cacheKey) {
        try {
            Object cached = redisTemplate.opsForValue().get(cacheKey);
            return cached != null ? cached.toString() : null;
        } catch (Exception e) { return null; }
    }

    private void cacheContent(String cacheKey, String content) {
        try { redisTemplate.opsForValue().set(cacheKey, content, CACHE_EXPIRE_HOURS, TimeUnit.HOURS); }
        catch (Exception e) { log.warn("缓存失败: {}", e.getMessage()); }
    }

    private boolean shouldUseCache(String keyword, String cachedContent) {
        return calculateSimilarity(keyword, cachedContent) > SIMILARITY_THRESHOLD;
    }

    private double calculateSimilarity(String s1, String s2) {
        if (s1 == null || s2 == null || s1.isEmpty() || s2.isEmpty()) return 0;
        int common = 0;
        for (char c : s1.toCharArray()) if (s2.indexOf(c) >= 0) common++;
        return (double) common / Math.max(s1.length(), s2.length());
    }

    public void clearCache(String platform, String keyword) {
        if (platform != null && keyword != null) {
            redisTemplate.delete(CACHE_PREFIX + platform + ":" + hashKeyword(keyword));
        }
    }

    public void clearAllCache() {
        Set<String> keys = redisTemplate.keys(CACHE_PREFIX + "*");
        if (keys != null && !keys.isEmpty()) redisTemplate.delete(keys);
    }

    @Data
    public static class GenerateResult {
        private String content;
        private boolean fromCache;
        private String keyword;
        private String platform;
        private Long contentId;
        private long generateTime;
        private String error;
    }
}

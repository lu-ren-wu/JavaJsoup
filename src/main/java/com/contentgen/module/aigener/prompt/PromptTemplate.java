package com.contentgen.module.aigener.prompt;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Component
@Slf4j
public class PromptTemplate {

    public static final String XIAOHONGSHU = "xiaohongshu";
    public static final String ZHIHU = "zhihu";
    public static final String WEIBO = "weibo";
    public static final String TOUTIAO = "toutiao";
    public static final String BAIJIA = "baijia";

    private final Map<String, String> templateCache = new ConcurrentHashMap<>();

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    @PostConstruct
    public void init() {
        loadDefaultTemplates();
        log.info("提示词模板加载完成，共 {} 个模板", templateCache.size());
    }

    private void loadDefaultTemplates() {
        templateCache.put(XIAOHONGSHU,
            "请为小红书平台生成一篇种草文案，要求：\n" +
            "1. 口语化表达，多使用第一人称\n" +
            "2. 多使用Emoji表情，增加趣味性\n" +
            "3. 分段短促，每段不超过3行\n" +
            "4. 突出真实体验和个人感受\n" +
            "5. 结尾引导评论和点赞\n\n" +
            "主题：{{topic}}\n" +
            "关键词：{{keywords}}\n" +
            "内容要求：{{requirements}}");

        templateCache.put(ZHIHU,
            "请为知乎平台生成一篇专业回答，要求：\n" +
            "1. 理性分析，数据支撑\n" +
            "2. 结构化输出，使用清晰的层次\n" +
            "3. 引用权威来源和数据\n" +
            "4. 逻辑严谨，论证充分\n" +
            "5. 适度使用markdown格式\n\n" +
            "问题：{{topic}}\n" +
            "分析角度：{{angles}}\n" +
            "字数要求：{{wordCount}}");

        templateCache.put(WEIBO,
            "请为微博平台生成一条热门微博，要求：\n" +
            "1. 简洁有力，不超过140字\n" +
            "2. 使用热门话题标签\n" +
            "3. 有争议性或共鸣点\n" +
            "4. 引导转发和评论\n\n" +
            "话题：{{topic}}\n" +
            "热点标签：{{hashtags}}");

        templateCache.put(TOUTIAO,
            "请为今日头条平台生成一篇资讯文章，要求：\n" +
            "1. 标题吸引人，有悬念感\n" +
            "2. 内容客观中立\n" +
            "3. 资讯性强，有新闻价值\n" +
            "4. 段落分明，重点突出\n\n" +
            "主题：{{topic}}\n" +
            "资讯角度：{{angles}}");

        templateCache.put(BAIJIA,
            "请为百家号平台生成一篇优质文章，要求：\n" +
            "1. 标题包含关键词，有搜索量\n" +
            "2. 结构清晰，图文并茂\n" +
            "3. 内容深度，有独特观点\n" +
            "4. 符合平台推荐机制\n\n" +
            "主题：{{topic}}\n" +
            "长尾关键词：{{keywords}}");
    }

    public String getTemplate(String templateName) {
        return templateCache.getOrDefault(templateName, getDefaultTemplate());
    }

    public String buildPrompt(String templateName, Map<String, String> variables) {
        String template = getTemplate(templateName);
        if (template == null) {
            return String.join("", variables.values());
        }

        String prompt = template;
        for (Map.Entry<String, String> entry : variables.entrySet()) {
            prompt = prompt.replace("{{" + entry.getKey() + "}}", entry.getValue());
        }

        return prompt;
    }

    public void addTemplate(String name, String content) {
        templateCache.put(name, content);
        log.info("添加自定义模板: {}", name);
    }

    public boolean removeTemplate(String name) {
        if (templateCache.containsKey(name)) {
            templateCache.remove(name);
            log.info("删除模板: {}", name);
            return true;
        }
        return false;
    }

    public Map<String, String> getAllTemplates() {
        return new ConcurrentHashMap<>(templateCache);
    }

    /**
     * 校验模板名是否在白名单内。
     */
    public boolean isValidTemplate(String templateName) {
        if (templateName == null) return false;
        return templateCache.containsKey(templateName);
    }

    /**
     * 列出所有合法模板名。
     */
    public java.util.Set<String> getTemplateNames() {
        return new java.util.HashSet<>(templateCache.keySet());
    }

    public String getDefaultTemplate() {
        return "请生成关于 {{topic}} 的内容，要求：\n" +
               "1. 语言通顺流畅\n" +
               "2. 内容丰富有深度\n" +
               "3. 结构清晰有条理\n\n" +
               "主题：{{topic}}\n" +
               "关键词：{{keywords}}";
    }

    public String loadTemplateFromFile(String fileName) {
        try {
            ClassPathResource resource = new ClassPathResource("prompt-templates/" + fileName);
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
                return reader.lines().collect(Collectors.joining("\n"));
            }
        } catch (Exception e) {
            log.warn("从文件加载模板失败: {}, 使用默认模板", fileName);
            return getDefaultTemplate();
        }
    }

    public void cacheToRedis(String templateName) {
        String template = templateCache.get(templateName);
        if (template != null) {
            redisTemplate.opsForValue().set("prompt:template:" + templateName, template);
            log.info("模板 {} 已缓存到Redis", templateName);
        }
    }

    public String loadFromRedis(String templateName) {
        Object cached = redisTemplate.opsForValue().get("prompt:template:" + templateName);
        if (cached != null) {
            log.debug("从Redis加载模板: {}", templateName);
            return cached.toString();
        }
        return getTemplate(templateName);
    }
}
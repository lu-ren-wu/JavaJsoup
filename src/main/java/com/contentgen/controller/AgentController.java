package com.contentgen.controller;

import com.contentgen.common.result.Result;
import com.contentgen.module.aigener.service.RewriteService;
import com.contentgen.module.content.evaluator.ContentEvaluator;
import com.contentgen.entity.Content;
import com.contentgen.repository.ContentRepository;
import com.contentgen.service.DynamicConfigService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import java.util.*;

/**
 * AI 智能体 Controller（轻量级 ReAct 模式）。
 *
 * 简化版实现：直接调 DeepSeek API + 工具调度，
 * 不依赖 LangChain4j（避免额外依赖）。
 *
 * 流程：
 * 1. 拼工具描述发给 LLM
 * 2. LLM 思考→选工具
 * 3. 解析响应，调对应工具
 * 4. 工具结果回传 LLM
 * 5. 重复直到 LLM 给出 final_answer 或达到 maxSteps
 *
 * <p>注意：本 controller 自己处理异常并以 {@code success=false} 的
 * 部分结果返回（保留 trace 方便排查），不走 {@code GlobalExceptionHandler}。
 */
@Slf4j
@RestController
@RequestMapping("/agent")
public class AgentController {

    @Autowired private ContentRepository contentRepository;
    @Autowired private ContentEvaluator contentEvaluator;
    @Autowired private RewriteService rewriteService;
    @Autowired private RestTemplate restTemplate;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private DynamicConfigService dynamicConfigService;

    // ---- 动态配置读取 ----
    private String deepseekApiKey() { return dynamicConfigService.getString("ai.deepseek.api-key", ""); }
    private String deepseekApiUrl() { return dynamicConfigService.getString("ai.deepseek.api-url", "https://api.deepseek.com/v1"); }
    private String deepseekModel()  { return dynamicConfigService.getString("ai.deepseek.model", "deepseek-chat"); }

    private static final String TOOL_DESC =
        "你可以使用以下工具（严格按 JSON 返回工具调用）：\n" +
        "1. generate_content(keyword, platform) - 生成内容\n" +
        "2. evaluate_content(content_id, title, body, platform) - 评估质量\n" +
        "3. rewrite_content(content_id, type, feedback) - 改写内容\n" +
        "4. get_content_info(content_id) - 查询内容\n" +
        "5. finalize_answer(answer) - 标记完成\n\n" +
        "返回格式：\n" +
        "- 调工具：{\"action\": \"工具名\", \"args\": {...}}\n" +
        "- 完成任务：{\"action\": \"finalize_answer\", \"args\": {\"answer\": \"...\"}}\n";

    @PostMapping("/execute")
    public Result<Map<String, Object>> execute(@RequestBody Map<String, Object> body) {
        String goal = (String) body.get("goal");
        if (goal == null || goal.isBlank()) return Result.error("goal 不能为空");
        String workflow = (String) body.getOrDefault("workflow", "FREE");
        int maxSteps = body.get("maxSteps") != null ? ((Number) body.get("maxSteps")).intValue() : 8;

        long start = System.currentTimeMillis();
        List<Map<String, Object>> trace = new ArrayList<>();
        List<String> toolsUsed = new ArrayList<>();
        String finalAnswer = null;
        Map<String, Object> artifacts = new LinkedHashMap<>();
        int step = 0;

        try {
            // 拼系统 prompt
            String systemPrompt = buildSystemPrompt(workflow) + "\n\n" + TOOL_DESC;

            // 消息历史
            List<Map<String, String>> messages = new ArrayList<>();
            messages.add(Map.of("role", "system", "content", systemPrompt));
            messages.add(Map.of("role", "user", "content", goal));

            while (step < maxSteps) {
                step++;
                // 调 LLM
                Map<String, Object> requestBody = new LinkedHashMap<>();
                requestBody.put("model", deepseekModel());
                requestBody.put("messages", messages);
                requestBody.put("temperature", 0.3);
                requestBody.put("max_tokens", 2000);
                requestBody.put("response_format", Map.of("type", "json_object"));

                HttpHeaders headers = new HttpHeaders();
                headers.setContentType(MediaType.APPLICATION_JSON);
                headers.setBearerAuth(deepseekApiKey());

                String responseJson = restTemplate.postForObject(
                        deepseekApiUrl() + "/chat/completions",
                        new HttpEntity<>(requestBody, headers),
                        String.class);

                JsonNode root = objectMapper.readTree(responseJson);
                String content = root.path("choices").path(0).path("message").path("content").asText();

                // 解析 LLM 输出（必须是 JSON）
                JsonNode action;
                try {
                    action = objectMapper.readTree(content);
                } catch (Exception e) {
                    // LLM 没返回 JSON 格式，标记完成
                    finalAnswer = content;
                    break;
                }

                String actionName = action.path("action").asText("");
                JsonNode args = action.path("args");

                // 调对应工具
                Map<String, Object> stepTrace = new LinkedHashMap<>();
                stepTrace.put("step", step);
                stepTrace.put("action", actionName);
                stepTrace.put("actionInput", args.toString());

                String observation;
                if ("finalize_answer".equals(actionName)) {
                    finalAnswer = args.path("answer").asText("(无答案)");
                    observation = "FINAL_ANSWER: " + finalAnswer;
                    stepTrace.put("observation", observation);
                    trace.add(stepTrace);
                    break;
                } else {
                    observation = invokeTool(actionName, args, artifacts);
                    stepTrace.put("observation", observation);
                    trace.add(stepTrace);
                    if (!toolsUsed.contains(actionName)) toolsUsed.add(actionName);
                }

                // 把工具结果回传给 LLM
                messages.add(Map.of("role", "assistant", "content", content));
                messages.add(Map.of("role", "user", "content", "工具结果: " + observation));
            }

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", finalAnswer != null);
            result.put("finalAnswer", finalAnswer != null ? finalAnswer : "达到最大步数未完成");
            result.put("trace", trace);
            result.put("totalSteps", step);
            result.put("toolsUsed", String.join(",", toolsUsed));
            result.put("costMs", System.currentTimeMillis() - start);
            result.put("status", finalAnswer != null ? "SUCCESS" : "PARTIAL");
            result.put("artifacts", artifacts);
            return Result.success(result, finalAnswer != null ? "执行成功" : "部分完成");

        } catch (Exception e) {
            log.error("Agent 执行失败", e);
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", false);
            result.put("errorMessage", e.getMessage());
            result.put("trace", trace);
            result.put("totalSteps", step);
            result.put("costMs", System.currentTimeMillis() - start);
            return Result.success(result, "执行失败");
        }
    }

    @GetMapping("/executions")
    public Result<List<Map<String, Object>>> listExecutions() {
        return Result.success(Collections.emptyList(), "暂无历史（v1 不持久化）");
    }

    @GetMapping("/workflows")
    public Result<Map<String, Object>> workflows() {
        Map<String, Object> map = new LinkedHashMap<>();
        for (String w : new String[]{"FREE", "STANDARD_PUBLISH", "QUALITY_IMPROVE", "AB_TEST", "MULTI_PLATFORM"}) {
            Map<String, Object> info = new LinkedHashMap<>();
            info.put("code", w);
            info.put("name", w);
            info.put("description", w);
            map.put(w, info);
        }
        return Result.success(map, "获取成功");
    }

    private String buildSystemPrompt(String workflow) {
        switch (workflow) {
            case "STANDARD_PUBLISH":
                return "你是标准发布助手：生成→评估→SEO→合规→总结";
            case "QUALITY_IMPROVE":
                return "你是质量提升助手：先评估，针对问题改写";
            case "AB_TEST":
                return "你是 A/B 测试助手：理解用户对比需求，给出方案";
            case "MULTI_PLATFORM":
                return "你是多平台适配助手：把同一主题适配到多个平台";
            default:
                return "你是 AI 内容创作助手，根据用户目标自主决策";
        }
    }

    private String invokeTool(String tool, JsonNode args, Map<String, Object> artifacts) {
        try {
            switch (tool) {
                case "generate_content": {
                    String keyword = args.path("keyword").asText("");
                    String platform = args.path("platform").asText("xiaohongshu");
                    Content c = Content.builder()
                            .title(keyword)
                            .body("（AI 待生成）")
                            .platform(platform)
                            .keywords(keyword)
                            .status("DRAFT")
                            .build();
                    c = contentRepository.save(c);
                    artifacts.put("contentId", c.getId());
                    return "{\"contentId\": " + c.getId() + ", \"status\": \"created\"}";
                }
                case "evaluate_content": {
                    Long contentId = args.path("content_id").asLong();
                    Content c = contentRepository.findById(contentId).orElse(null);
                    if (c == null) return "{\"error\": \"内容不存在\"}";
                    ContentEvaluator.EvaluationResult eval = contentEvaluator.evaluate(
                            c.getTitle(), c.getBody(), c.getPlatform());
                    return objectMapper.writeValueAsString(eval.toMap());
                }
                case "rewrite_content": {
                    Long contentId = args.path("content_id").asLong();
                    String type = args.path("type").asText("REWRITE");
                    String feedback = args.path("feedback").asText("");
                    RewriteService.RewriteResult r = rewriteService.rewrite(contentId, type, feedback, "agent");
                    return String.format("{\"success\": %s, \"qualified\": %s, \"qualityScore\": %s}",
                            r.isSuccess(), r.getQualified(), r.getQualityScore());
                }
                case "get_content_info": {
                    Long contentId = args.path("content_id").asLong();
                    Content c = contentRepository.findById(contentId).orElse(null);
                    if (c == null) return "{\"error\": \"内容不存在\"}";
                    return objectMapper.writeValueAsString(c);
                }
                default:
                    return "{\"error\": \"未知工具: " + tool + "\"}";
            }
        } catch (Exception e) {
            return "{\"error\": \"" + e.getMessage().replace("\"", "'") + "\"}";
        }
    }
}

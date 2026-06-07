package com.contentgen.module.aigener.gateway;

import com.contentgen.service.DynamicConfigService;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Primary;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.*;

@Component
@Primary
@Slf4j
public class DeepSeekAdapter implements AiGateway {

    @Autowired
    private DynamicConfigService cfg;

    private final RestTemplate restTemplate = new RestTemplate();

    // ---- 动态配置读取（实时从 DB/yml 拿值，支持热更新） ----
    private String apiUrl()      { return cfg.getString("ai.deepseek.api-url", "https://api.deepseek.com/v1"); }
    private String apiKey()      { return cfg.getString("ai.deepseek.api-key", ""); }
    private String model()       { return cfg.getString("ai.deepseek.model", "deepseek-chat"); }
    private double temperature() { return cfg.getDouble("ai.deepseek.temperature", 0.7); }
    private int maxTokens()      { return cfg.getInt("ai.deepseek.max-tokens", 2000); }

    @Override
    public String generate(String prompt, Map<String, Object> params) {
        log.info("调用 DeepSeek API 生成内容...");

        if (!validate()) {
            throw new RuntimeException("DeepSeek API 配置无效，请检查 api-key 配置");
        }

        try {
            String systemPrompt = params.containsKey("system") ? (String) params.get("system") : null;
            String requestBody = buildRequestBody(prompt, systemPrompt, params);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("Authorization", "Bearer " + apiKey());

            HttpEntity<String> entity = new HttpEntity<>(requestBody, headers);
            String endpoint = apiUrl() + "/chat/completions";

            log.debug("DeepSeek 请求 endpoint: {}, model: {}", endpoint, model());
            ResponseEntity<DeepSeekResponse> response = restTemplate.exchange(
                endpoint,
                HttpMethod.POST,
                entity,
                DeepSeekResponse.class
            );

            if (response.getBody() != null && response.getBody().getChoices() != null
                    && !response.getBody().getChoices().isEmpty()) {
                String content = response.getBody().getChoices().get(0).getMessage().getContent();
                log.info("DeepSeek 生成完成，长度: {}", content != null ? content.length() : 0);
                return content;
            }

            log.warn("DeepSeek 返回内容为空");
            return "";
        } catch (Exception e) {
            log.error("DeepSeek API 调用失败: {}", e.getMessage());
            throw new RuntimeException("AI 生成失败: " + e.getMessage(), e);
        }
    }

    @Override
    public String generateWithTemplate(String templateName, Map<String, Object> variables) {
        log.info("使用模板 {} 生成内容", templateName);
        return generate("模板内容生成: " + templateName, variables);
    }

    @Override
    public boolean validate() {
        String k = apiKey();
        String u = apiUrl();
        boolean valid = k != null && !k.isEmpty() && !k.equals("your-api-key-here")
            && u != null && !u.isEmpty();
        if (!valid) {
            log.warn("DeepSeek 配置无效: apiKey={}, apiUrl={}",
                k != null ? "已设置" : "未设置",
                u != null ? "已设置" : "未设置");
        }
        return valid;
    }

    private String buildRequestBody(String prompt, String systemPrompt, Map<String, Object> params) {
        double temp = params.containsKey("temperature")
            ? ((Number) params.get("temperature")).doubleValue()
            : temperature();
        int tokens = params.containsKey("max_tokens")
            ? ((Number) params.get("max_tokens")).intValue()
            : maxTokens();

        StringBuilder json = new StringBuilder();
        json.append("{\n");
        json.append("    \"model\": \"").append(escapeJson(model())).append("\",\n");
        json.append("    \"messages\": [");

        if (systemPrompt != null && !systemPrompt.isEmpty()) {
            json.append("\n        {\"role\": \"system\", \"content\": \"")
                .append(escapeJson(systemPrompt))
                .append("\"},");
        }

        json.append("\n        {\"role\": \"user\", \"content\": \"")
            .append(escapeJson(prompt))
            .append("\"}\n");
        json.append("    ],\n");
        json.append("    \"temperature\": ").append(String.format("%.2f", temp)).append(",\n");
        json.append("    \"max_tokens\": ").append(tokens).append("\n");
        json.append("}");

        return json.toString();
    }

    private String escapeJson(String value) {
        if (value == null) return "";
        return value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
            .replace("\t", "\\t");
    }

    public String getModelName() {
        return model();
    }

    public double getTemperature() {
        return temperature();
    }

    public int getMaxTokens() {
        return maxTokens();
    }

    @Data
    public static class DeepSeekResponse {
        private String id;
        private String object;
        private long created;
        private String model;
        private List<Choice> choices;
        private Usage usage;

        @Data
        public static class Choice {
            private int index;
            private Message message;
            private String finishReason;

            public Message getMessage() { return message; }
            public void setMessage(Message message) { this.message = message; }
        }

        @Data
        public static class Message {
            private String role;
            private String content;

            public String getContent() { return content; }
            public void setContent(String content) { this.content = content; }
        }

        @Data
        public static class Usage {
            private int promptTokens;
            private int completionTokens;
            private int totalTokens;
        }
    }
}

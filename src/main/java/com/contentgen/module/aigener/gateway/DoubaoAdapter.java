package com.contentgen.module.aigener.gateway;

import com.contentgen.service.DynamicConfigService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Component
@Slf4j
public class DoubaoAdapter implements AiGateway {

    @Autowired
    private DynamicConfigService cfg;

    private String apiUrl() { return cfg.getString("ai.doubao.api-url", ""); }
    private String apiKey() { return cfg.getString("ai.doubao.api-key", ""); }
    private String model()  { return cfg.getString("ai.doubao.model", "doubao-pro"); }

    private final RestTemplate restTemplate = new RestTemplate();

    @Override
    public String generate(String prompt, Map<String, Object> params) {
        log.info("使用豆包生成内容...");

        if (!validate()) {
            throw new RuntimeException("豆包 API 配置无效");
        }

        try {
            String requestBody = buildRequestBody(prompt, params);

            org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
            headers.setContentType(org.springframework.http.MediaType.APPLICATION_JSON);
            headers.set("Authorization", "Bearer " + apiKey());

            org.springframework.http.HttpEntity<String> entity = new org.springframework.http.HttpEntity<>(requestBody, headers);

            String endpoint = apiUrl() + "/chat/completions";
            var response = restTemplate.exchange(
                endpoint,
                org.springframework.http.HttpMethod.POST,
                entity,
                DoubaoResponse.class
            );

            if (response.getBody() != null && response.getBody().getChoices() != null) {
                return response.getBody().getChoices().get(0).getMessage().getContent();
            }

            return "豆包生成的内容（模拟）";
        } catch (Exception e) {
            log.error("豆包调用失败: {}", e.getMessage());
            return "豆包生成的内容（降级返回）";
        }
    }

    @Override
    public String generateWithTemplate(String templateName, Map<String, Object> variables) {
        log.info("使用模板生成: {}", templateName);
        String prompt = buildPromptFromTemplate(templateName, variables);
        return generate(prompt, variables);
    }

    @Override
    public boolean validate() {
        String k = apiKey();
        String u = apiUrl();
        return k != null && !k.isEmpty() && !k.equals("your-api-key")
            && u != null && !u.isEmpty();
    }

    private String buildRequestBody(String prompt, Map<String, Object> params) {
        return String.format("{\n" +
            "    \"model\": \"%s\",\n" +
            "    \"messages\": [{\"role\": \"user\", \"content\": \"%s\"}],\n" +
            "    \"temperature\": %.2f,\n" +
            "    \"max_tokens\": %d\n" +
            "}",
            model(),
            prompt.replace("\"", "\\\""),
            params.getOrDefault("temperature", 0.7),
            params.getOrDefault("max_tokens", 2000)
        );
    }

    private String buildPromptFromTemplate(String templateName, Map<String, Object> variables) {
        return "模板: " + templateName + ", 变量: " + variables;
    }

    public static class DoubaoResponse {
        private String id;
        private String object;
        private long created;
        private String model;
        private java.util.List<Choice> choices;
        private Usage usage;

        public static class Choice {
            private int index;
            private Message message;
            private String finishReason;

            public Message getMessage() { return message; }
            public void setMessage(Message message) { this.message = message; }
        }

        public static class Message {
            private String role;
            private String content;

            public String getContent() { return content; }
            public void setContent(String content) { this.content = content; }
        }

        public static class Usage {
            private int promptTokens;
            private int completionTokens;
            private int totalTokens;
        }

        public java.util.List<Choice> getChoices() { return choices; }
        public void setChoices(java.util.List<Choice> choices) { this.choices = choices; }
    }
}
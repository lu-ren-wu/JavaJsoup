package com.contentgen.module.aigener.gateway;

import com.contentgen.service.DynamicConfigService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Component
@Slf4j
public class BaiduAdapter implements AiGateway {

    @Autowired
    private DynamicConfigService cfg;

    private String apiKey()    { return cfg.getString("ai.baidu.api-key", ""); }
    private String secretKey() { return cfg.getString("ai.baidu.secret-key", ""); }
    private String apiUrl()    { return cfg.getString("ai.baidu.api-url", "https://aip.baidubce.com"); }

    private String accessToken;
    private long tokenExpireTime = 0;

    private final RestTemplate restTemplate = new RestTemplate();

    @Override
    public String generate(String prompt, Map<String, Object> params) {
        log.info("使用百度文心生成内容...");

        if (!validate()) {
            throw new RuntimeException("百度文心 API 配置无效");
        }

        try {
            ensureAccessToken();
            String requestBody = buildRequestBody(prompt, params);

            org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
            headers.setContentType(org.springframework.http.MediaType.APPLICATION_JSON);

            org.springframework.http.HttpEntity<String> entity = new org.springframework.http.HttpEntity<>(requestBody, headers);
            String endpoint = apiUrl() + "/rpc/2.0/ai_custom/v1/wenxinworkshop/chat/completions?access_token=" + accessToken;

            var response = restTemplate.exchange(
                endpoint,
                org.springframework.http.HttpMethod.POST,
                entity,
                BaiduResponse.class
            );

            if (response.getBody() != null && response.getBody().getResult() != null) {
                return response.getBody().getResult();
            }

            return "百度文心生成的内容（模拟）";
        } catch (Exception e) {
            log.error("百度文心调用失败: {}", e.getMessage());
            return "百度文心生成的内容（降级返回）";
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
        String s = secretKey();
        return k != null && !k.isEmpty() && !k.equals("your-api-key")
            && s != null && !s.isEmpty() && !s.equals("your-secret-key");
    }

    private void ensureAccessToken() throws Exception {
        if (accessToken != null && System.currentTimeMillis() < tokenExpireTime) {
            return;
        }

        String tokenUrl = apiUrl() + "/oauth/2.0/token?grant_type=client_credentials" +
            "&client_id=" + apiKey() +
            "&client_secret=" + secretKey();

        var response = restTemplate.getForEntity(tokenUrl, Map.class);
        if (response.getBody() != null) {
            accessToken = (String) response.getBody().get("access_token");
            Integer expiresIn = (Integer) response.getBody().get("expires_in");
            if (expiresIn != null) {
                tokenExpireTime = System.currentTimeMillis() + (expiresIn - 60) * 1000L;
            }
        }
    }

    private String buildRequestBody(String prompt, Map<String, Object> params) {
        return String.format("{\n" +
            "    \"messages\": [{\"role\": \"user\", \"content\": \"%s\"}],\n" +
            "    \"temperature\": %.2f,\n" +
            "    \"max_tokens\": %d\n" +
            "}",
            prompt.replace("\"", "\\\""),
            params.getOrDefault("temperature", 0.7),
            params.getOrDefault("max_tokens", 2000)
        );
    }

    private String buildPromptFromTemplate(String templateName, Map<String, Object> variables) {
        return "模板: " + templateName + ", 变量: " + variables;
    }

    public static class BaiduResponse {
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

        public String getResult() {
            if (choices != null && !choices.isEmpty()) {
                Message msg = choices.get(0).getMessage();
                return msg != null ? msg.getContent() : null;
            }
            return null;
        }

        public java.util.List<Choice> getChoices() { return choices; }
        public void setChoices(java.util.List<Choice> choices) { this.choices = choices; }
    }
}
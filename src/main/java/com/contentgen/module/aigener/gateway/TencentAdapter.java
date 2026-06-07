package com.contentgen.module.aigener.gateway;

import com.contentgen.service.DynamicConfigService;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.http.*;
import java.util.Map;

@Component
@Slf4j
public class TencentAdapter implements AiGateway {

    @Autowired
    private DynamicConfigService cfg;

    private String appId()  { return cfg.getString("ai.tencent.app-id", ""); }
    private String appKey() { return cfg.getString("ai.tencent.app-key", ""); }
    private String apiUrl() { return cfg.getString("ai.tencent.api-url", "https://api.tencentcloudapi.com/v1"); }

    private final RestTemplate restTemplate = new RestTemplate();

    @Override
    public String generate(String prompt, Map<String, Object> params) {
        log.info("使用腾讯元宝生成内容...");

        if (!validate()) {
            throw new RuntimeException("腾讯元宝 API 配置无效");
        }

        try {
            String requestBody = buildRequestBody(prompt, params);
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("Authorization", "Appid " + appId() + ", SecretKey " + appKey());

            HttpEntity<String> entity = new HttpEntity<>(requestBody, headers);
            ResponseEntity<TencentResponse> response = restTemplate.exchange(
                apiUrl() + "/text/generation",
                HttpMethod.POST,
                entity,
                TencentResponse.class
            );

            if (response.getBody() != null && response.getBody().getChoices() != null) {
                return response.getBody().getChoices().get(0).getText();
            }

            return "腾讯元宝生成的内容（模拟）";
        } catch (Exception e) {
            log.error("腾讯元宝调用失败: {}", e.getMessage());
            return "腾讯元宝生成的内容（降级返回）";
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
        String id  = appId();
        String key = appKey();
        return id != null && !id.isEmpty() && !id.equals("your-app-id")
            && key != null && !key.isEmpty() && !key.equals("your-app-key");
    }

    private String buildRequestBody(String prompt, Map<String, Object> params) {
        return String.format("{\n" +
            "    \"prompt\": \"%s\",\n" +
            "    \"temperature\": %.2f,\n" +
            "    \"max_tokens\": %d\n" +
            "}",
            prompt,
            params.getOrDefault("temperature", 0.7),
            params.getOrDefault("max_tokens", 2000)
        );
    }

    private String buildPromptFromTemplate(String templateName, Map<String, Object> variables) {
        return "模板: " + templateName + ", 变量: " + variables;
    }

    @Data
    public static class TencentResponse {
        private String id;
        private String object;
        private long created;
        private String model;
        private java.util.List<Choice> choices;

        @Data
        public static class Choice {
            private int index;
            private Map<String, String> messages;
            private String text;
        }
    }
}
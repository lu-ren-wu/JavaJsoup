package com.contentgen.module.publish.wechat;

import com.contentgen.config.WechatProperties;
import com.contentgen.module.publish.wechat.dto.Article;
import com.contentgen.module.publish.wechat.dto.WechatResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class WechatApiClient {

    @Autowired private WechatTokenManager tokenManager;
    @Autowired private WechatProperties properties;
    @Autowired private RestTemplate restTemplate;
    @Autowired private ObjectMapper objectMapper;

    private static final String API_DRAFT_ADD     = "%s/cgi-bin/draft/add?access_token=%s";
    private static final String API_FREE_PUBLISH  = "%s/cgi-bin/freepublish/submit?access_token=%s";
    private static final String API_GET_PUBLISH   = "%s/cgi-bin/freepublish/get?access_token=%s";

    public String addDraft(String appId, String appSecret, List<Article> articles) {
        String token = tokenManager.getAccessToken(appId, appSecret);
        String url = String.format(API_DRAFT_ADD, properties.getApiBase(), token);
        Map<String, Object> body = new HashMap<>();
        body.put("articles", articles);
        WechatResponse wr = callWithTokenRetry(appId, appSecret, url, body, "新增草稿");
        return wr.getMediaId();
    }

    public String publishDraft(String appId, String appSecret, String draftMediaId) {
        String token = tokenManager.getAccessToken(appId, appSecret);
        String url = String.format(API_FREE_PUBLISH, properties.getApiBase(), token);
        Map<String, Object> body = new HashMap<>();
        body.put("media_id", draftMediaId);
        WechatResponse wr = callWithTokenRetry(appId, appSecret, url, body, "发布草稿");
        return wr.getPublishId();
    }

    public WechatResponse getPublishStatus(String appId, String appSecret, String publishId) {
        String token = tokenManager.getAccessToken(appId, appSecret);
        String url = String.format(API_GET_PUBLISH, properties.getApiBase(), token);
        Map<String, Object> body = new HashMap<>();
        body.put("publish_id", publishId);
        return callWithTokenRetry(appId, appSecret, url, body, "查询发布状态");
    }

    private WechatResponse callWithTokenRetry(String appId, String appSecret, String url,
                                              Object body, String action) {
        try {
            return callAndParse(url, body, action);
        } catch (WechatApiException e) {
            if (e.getErrCode() == 40001 || e.getErrCode() == 42001 || e.getErrCode() == 40014) {
                log.warn("access_token 过期 (errcode={})，强制刷新后重试: action={}", e.getErrCode(), action);
                tokenManager.invalidate(appId);
                String newToken = tokenManager.getAccessToken(appId, appSecret);
                String retryUrl = url.replaceFirst("access_token=[^&]+", "access_token=" + newToken);
                return callAndParse(retryUrl, body, action + "(重试)");
            }
            throw e;
        }
    }

    private WechatResponse callAndParse(String url, Object body, String action) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<Object> entity = new HttpEntity<>(body, headers);

        String json = restTemplate.postForObject(url, entity, String.class);
        try {
            WechatResponse wr = objectMapper.readValue(json, WechatResponse.class);
            if (wr.getErrCode() != null && wr.getErrCode() != 0) {
                log.error("{} 失败: errcode={}, errmsg={}", action, wr.getErrCode(), wr.getErrMsg());
                throw new WechatApiException(wr.getErrCode(), wr.getErrMsg());
            }
            return wr;
        } catch (WechatApiException e) {
            throw e;
        } catch (Exception e) {
            log.error("{} 解析响应失败: {}", action, json, e);
            throw new WechatApiException(-2, "解析响应失败: " + e.getMessage());
        }
    }
}

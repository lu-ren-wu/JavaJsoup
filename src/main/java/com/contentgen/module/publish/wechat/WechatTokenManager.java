package com.contentgen.module.publish.wechat;

import com.contentgen.config.WechatProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

@Slf4j
@Component
public class WechatTokenManager {

    private static final String REDIS_KEY_PREFIX = "wechat:token:";
    private static final long REFRESH_BEFORE_SECONDS = 300;

    @Autowired private WechatProperties properties;
    @Autowired private StringRedisTemplate redisTemplate;
    @Autowired private RestTemplate restTemplate;
    @Autowired private ObjectMapper objectMapper;

    private final ConcurrentHashMap<String, ReentrantLock> locks = new ConcurrentHashMap<>();

    public String getAccessToken(String appId, String appSecret) {
        String redisKey = REDIS_KEY_PREFIX + appId;
        String cached = redisTemplate.opsForValue().get(redisKey);
        if (cached != null) return cached;

        ReentrantLock lock = locks.computeIfAbsent(appId, k -> new ReentrantLock());
        lock.lock();
        try {
            cached = redisTemplate.opsForValue().get(redisKey);
            if (cached != null) return cached;
            return fetchAndCache(appId, appSecret, redisKey);
        } finally {
            lock.unlock();
        }
    }

    public void invalidate(String appId) {
        redisTemplate.delete(REDIS_KEY_PREFIX + appId);
    }

    private String fetchAndCache(String appId, String appSecret, String redisKey) {
        String url = String.format("%s/cgi-bin/token?grant_type=client_credential&appid=%s&secret=%s",
                properties.getApiBase(), appId, appSecret);
        try {
            String response = restTemplate.getForObject(url, String.class);
            JsonNode json = objectMapper.readTree(response);
            int errCode = json.path("errcode").asInt(0);
            if (errCode != 0) {
                throw new WechatApiException(errCode, "获取 access_token 失败: " + json.path("errmsg").asText());
            }
            String token = json.get("access_token").asText();
            int expiresIn = json.get("expires_in").asInt();
            int cacheSeconds = (int) (expiresIn - REFRESH_BEFORE_SECONDS);
            redisTemplate.opsForValue().set(redisKey, token, Duration.ofSeconds(cacheSeconds));
            log.info("access_token 已缓存: appId={}, ttl={}s", appId, cacheSeconds);
            return token;
        } catch (WechatApiException e) {
            throw e;
        } catch (Exception e) {
            throw new WechatApiException(-1, "获取 access_token 异常: " + e.getMessage());
        }
    }
}

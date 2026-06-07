package com.contentgen.common.mq;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

/**
 * 异步消息生产者。
 *
 * <p>当前唯一活跃消费者为 {@code PublishScheduler}，由本类 {@link #sendPublishMessage} 投递。
 * 原热点/内容队列随爬虫与异步生成器下线，已移除。
 */
@Component
@Slf4j
public class MessageProducer {

    private static final String PUBLISH_QUEUE_KEY = "contentgen:publish:queue";

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    public void sendPublishMessage(String contentId, String platform, long scheduleTime) {
        try {
            PublishMessage message = new PublishMessage();
            message.setContentId(contentId);
            message.setPlatform(platform);
            message.setScheduleTime(scheduleTime);
            message.setTimestamp(System.currentTimeMillis());

            redisTemplate.opsForList().rightPush(PUBLISH_QUEUE_KEY, objectMapper.writeValueAsString(message));
            log.info("发送发布消息: contentId={}, platform={}, scheduleTime={}",
                contentId, platform, scheduleTime);
        } catch (JsonProcessingException e) {
            log.error("序列化发布消息失败: {}", e.getMessage());
        }
    }

    @Getter
    @Setter
    @NoArgsConstructor
    public static class PublishMessage {
        private String contentId;
        private String platform;
        private long scheduleTime;
        private long timestamp;
    }
}

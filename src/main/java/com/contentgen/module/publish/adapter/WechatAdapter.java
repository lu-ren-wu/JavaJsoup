package com.contentgen.module.publish.adapter;

import com.contentgen.config.WechatProperties;
import com.contentgen.entity.Content;
import com.contentgen.module.publish.service.PublishRecordService;
import com.contentgen.module.publish.wechat.WechatApiClient;
import com.contentgen.module.publish.wechat.WechatApiException;
import com.contentgen.module.publish.wechat.dto.Article;
import com.contentgen.module.publish.wechat.dto.WechatResponse;
import com.contentgen.repository.ContentRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Map;

/**
 * 微信公众号发布适配器（核心平台，每天限 1 篇）。
 *
 * <p>本类是微信发布的唯一入口：参数解析 → 草稿创建 → 发布 → 持久化记录
 * → 更新 Content 状态，全部在此完成。底层 REST 调用委托给 {@link WechatApiClient}。
 */
@Slf4j
@Component
public class WechatAdapter extends AbstractPublishAdapter {

    private static final String PLATFORM_NAME = "wechat";
    private static final int MAX_DAILY = 1;
    private static final int MIN_INTERVAL_SECONDS = 86400;
    private static final long PUBLISH_TIMEOUT_MS = 30_000L;

    @Autowired private WechatApiClient apiClient;
    @Autowired private WechatProperties properties;
    @Autowired(required = false) private ContentRepository contentRepository;
    @Autowired(required = false) private PublishRecordService recordService;

    @Override public String getPlatformName()       { return PLATFORM_NAME; }
    @Override public int    getMaxDailyPublish()    { return MAX_DAILY; }
    @Override public int    getMinIntervalSeconds() { return MIN_INTERVAL_SECONDS; }

    @Override
    public PublishResult publish(String title, String content, Map<String, Object> params) {
        PublishResult result = new PublishResult();
        result.setPlatform(PLATFORM_NAME);

        if (!properties.isEnabled()) return mockResult();
        if (!isHealthy() || !canPublish()) {
            result.setSuccess(false);
            result.setMessage("平台异常或已达上限");
            return result;
        }

        String accountId = params != null && params.get("accountId") != null
                ? params.get("accountId").toString() : null;
        Content contentEntity = buildContent(title, content, params);

        try {
            WechatProperties.Account account = findAccount(accountId);
            if (account == null) {
                result.setSuccess(false);
                result.setMessage("未找到公众号账号: " + accountId);
                markUnhealthy("账号未找到: " + accountId);
                return result;
            }

            String draftMediaId = apiClient.addDraft(
                    account.getAppId(), account.getAppSecret(),
                    Collections.singletonList(buildArticle(contentEntity)));
            log.info("微信草稿已创建: mediaId={}", draftMediaId);

            String publishId = apiClient.publishDraft(
                    account.getAppId(), account.getAppSecret(), draftMediaId);
            log.info("微信发布任务已提交: publishId={}", publishId);

            String articleId = waitForPublishComplete(account, publishId);
            String articleUrl = "https://mp.weixin.qq.com/s/" + articleId;

            if (recordService != null) {
                recordService.saveSuccess(contentEntity.getId(), PLATFORM_NAME, articleId, articleUrl, accountId);
            }
            updateContent(contentEntity, articleId, articleUrl);

            result.setSuccess(true);
            result.setMessage("发布成功");
            result.setArticleId(articleId);
            result.setArticleUrl(articleUrl);
            recordPublish();
            return result;

        } catch (WechatApiException e) {
            log.error("微信发布失败: errcode={}, msg={}", e.getErrCode(), e.getMessage());
            markUnhealthy("errcode=" + e.getErrCode() + " " + e.getMessage());
            if (recordService != null && contentEntity.getId() != null) {
                recordService.saveFailure(contentEntity.getId(), PLATFORM_NAME, accountId, e.getMessage());
            }
            result.setSuccess(false);
            result.setMessage("微信 API 错误 [" + e.getErrCode() + "]: " + e.getMessage());
            return result;
        } catch (Exception e) {
            log.error("微信发布异常", e);
            markUnhealthy(e.getMessage());
            if (recordService != null && contentEntity.getId() != null) {
                recordService.saveFailure(contentEntity.getId(), PLATFORM_NAME, accountId, e.getMessage());
            }
            result.setSuccess(false);
            result.setMessage("发布异常: " + e.getMessage());
            return result;
        }
    }

    @Override
    public boolean validate() {
        return properties.isEnabled()
                && properties.getAccounts() != null
                && !properties.getAccounts().isEmpty()
                && properties.getAccounts().stream().anyMatch(WechatProperties.Account::isEnabled);
    }

    private PublishResult mockResult() {
        PublishResult r = new PublishResult();
        r.setPlatform(PLATFORM_NAME);
        r.setSuccess(true);
        r.setMessage("Mock 发布");
        r.setArticleId("wx_mock_" + System.currentTimeMillis());
        r.setArticleUrl("https://mp.weixin.qq.com/s/mock");
        return r;
    }

    private Article buildArticle(Content content) {
        return Article.builder()
                .title(content.getTitle())
                .content(escapeHtml(content.getBody()))
                .digest(extractDigest(content.getBody()))
                .contentSourceUrl(content.getArticleUrl() != null ? content.getArticleUrl() : "")
                .needOpenComment(1)
                .onlyFansCanComment(0)
                .author("")
                .build();
    }

    private Content buildContent(String title, String body, Map<String, Object> params) {
        if (params != null && params.get("contentId") != null && contentRepository != null) {
            try {
                Long contentId = Long.valueOf(params.get("contentId").toString());
                return contentRepository.findById(contentId).orElseGet(() -> {
                    Content c = new Content();
                    c.setTitle(title);
                    c.setBody(body);
                    return c;
                });
            } catch (Exception e) {
                log.warn("查 Content 失败: {}", e.getMessage());
            }
        }
        Content c = new Content();
        c.setTitle(title);
        c.setBody(body);
        return c;
    }

    private String waitForPublishComplete(WechatProperties.Account account, String publishId) {
        long deadline = System.currentTimeMillis() + PUBLISH_TIMEOUT_MS;
        while (System.currentTimeMillis() < deadline) {
            WechatResponse status = apiClient.getPublishStatus(
                    account.getAppId(), account.getAppSecret(), publishId);
            Integer code = status.getPublishStatus();
            if (code != null) {
                if (code == 0) return status.getArticleId();
                if (code == 2) throw new WechatApiException(-3, "微信端发布失败: " + status.getErrMsg());
                if (code == 3) throw new WechatApiException(-4, "文章已被删除");
            }
            try { Thread.sleep(1500); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
        }
        throw new WechatApiException(-5, "微信发布超时（30s）");
    }

    private void updateContent(Content content, String articleId, String articleUrl) {
        if (contentRepository == null) return;
        content.setArticleId(articleId);
        content.setArticleUrl(articleUrl);
        content.setStatus("PUBLISHED");
        content.setPublishTime(LocalDateTime.now());
        contentRepository.save(content);
    }

    private WechatProperties.Account findAccount(String accountId) {
        if (properties.getAccounts() == null) return null;
        if (accountId == null) {
            return properties.getAccounts().stream()
                    .filter(WechatProperties.Account::isEnabled)
                    .findFirst().orElse(null);
        }
        return properties.getAccounts().stream()
                .filter(a -> accountId.equals(a.getAccountId()))
                .findFirst().orElse(null);
    }

    private static String extractDigest(String body) {
        if (body == null) return "";
        String plain = body.replaceAll("[#*`>\\-\\n\\r]", "").trim();
        return plain.length() > 54 ? plain.substring(0, 54) : plain;
    }

    private static String escapeHtml(String text) {
        if (text == null) return "";
        return text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;");
    }
}

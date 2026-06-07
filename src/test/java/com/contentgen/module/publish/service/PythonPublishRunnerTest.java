package com.contentgen.module.publish.service;

import com.contentgen.module.publish.adapter.PublishAdapter;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link PythonPublishRunner#parsePythonResult(String, String)} 单元测试。
 *
 * <p>原实现用 {@code lastIndexOf('{')}/{@code lastIndexOf('}')} 暴力截 JSON，
 * 是历史 bug 重灾区。该测试保护：纯 JSON、混在 selenium 日志里的 JSON、解析失败降级、空输出。
 */
class PythonPublishRunnerTest {

    private final PythonPublishRunner runner = new PythonPublishRunner();

    @Test
    void pureJson_parsesAllFields() {
        String stdout = "{\"code\":200,\"message\":\"ok\",\"data\":{\"success\":true,\"article_id\":\"abc123\",\"url\":\"https://zhuanlan.zhihu.com/p/abc123\"}}";
        PublishAdapter.PublishResult r = runner.parsePythonResult("zhihu", stdout);
        assertTrue(r.isSuccess());
        assertEquals("ok", r.getMessage());
        assertEquals("abc123", r.getArticleId());
        assertEquals("https://zhuanlan.zhihu.com/p/abc123", r.getArticleUrl());
        assertEquals("zhihu", r.getPlatform());
    }

    @Test
    void jsonAmongSeleniumLogs_extractsByLastBraces() {
        // 模拟 selenium 把一堆 INFO 日志打到 stdout，JSON 在最末尾
        String stdout = "INFO:WebDriver:Initializing Chrome\n"
                + "DEBUG:cookies loaded\n"
                + "INFO:clicking submit button\n"
                + "{\"code\":200,\"message\":\"ok\",\"data\":{\"success\":true,\"article_id\":\"xhs_42\",\"url\":\"https://www.xiaohongshu.com/explore/42\"}}\n"
                + "INFO:browser closed\n";
        PublishAdapter.PublishResult r = runner.parsePythonResult("xiaohongshu", stdout);
        assertTrue(r.isSuccess());
        assertEquals("xhs_42", r.getArticleId());
        assertEquals("https://www.xiaohongshu.com/explore/42", r.getArticleUrl());
    }

    @Test
    void failureMessage_extracted() {
        String stdout = "{\"code\":500,\"message\":\"errcode=45009: 调用频率超限\",\"data\":{\"success\":false}}";
        PublishAdapter.PublishResult r = runner.parsePythonResult("wechat", stdout);
        assertFalse(r.isSuccess());
        assertEquals("errcode=45009: 调用频率超限", r.getMessage());
    }

    @Test
    void noJsonInOutput_fallsBackToPlatformMock() {
        // Python 进程虽然 exit=0 但没输出 JSON（历史 bug 出现过）
        String stdout = "WARNING:selenium.common.exceptions.NoSuchElementException: element not found";
        PublishAdapter.PublishResult r = runner.parsePythonResult("weibo", stdout);
        // 降级策略：success=true, message 是截断的输出, articleId 是 platform+timestamp
        assertTrue(r.isSuccess(), "解析失败时降级为 success=true（行为兼容旧逻辑）");
        assertTrue(r.getMessage().contains("WARNING"));
        assertTrue(r.getArticleId().startsWith("weibo_"), r.getArticleId());
    }

    @Test
    void emptyOutput_fallsBackGracefully() {
        PublishAdapter.PublishResult r = runner.parsePythonResult("toutiao", "");
        assertTrue(r.isSuccess());
        assertEquals("toutiao", r.getPlatform());
        assertNotNull(r.getArticleId());
    }

    @Test
    void malformedJson_fallsBackGracefully() {
        // 大括号不匹配
        String stdout = "{code:200, broken json";
        PublishAdapter.PublishResult r = runner.parsePythonResult("douyin", stdout);
        assertTrue(r.isSuccess());
    }
}

package com.contentgen.module.publish.filter;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link SensitiveWordFilter} 单元测试。
 *
 * <p>覆盖：正常文本、单敏感词、邮箱/手机号/URL、用户自定义词、空输入。
 */
class SensitiveWordFilterTest {

    private SensitiveWordFilter filter;

    @BeforeEach
    void setUp() {
        filter = new SensitiveWordFilter();
        filter.init();
    }

    @Test
    void cleanText_shouldNotDetect() {
        SensitiveWordFilter.FilterResult r = filter.filter("这是一段正常的科技类内容。");
        assertFalse(r.isHasSensitiveWord());
        assertTrue(r.getSensitiveWords().isEmpty());
        assertEquals("这是一段正常的科技类内容。", r.getFilteredContent());
    }

    @Test
    void sensitiveWord_shouldBeMasked() {
        // 用 "诈骗"（没有更长的复合词），避免 Set 迭代顺序导致 sensitiveWords 列表顺序不稳
        SensitiveWordFilter.FilterResult r = filter.filter("本站不参与任何诈骗活动");
        assertTrue(r.isHasSensitiveWord());
        assertTrue(r.getSensitiveWords().contains("诈骗"));
        assertTrue(r.getFilteredContent().contains("***"));
        assertFalse(r.getFilteredContent().contains("诈骗"));
    }

    @Test
    void emailPhoneUrl_shouldBeMasked() {
        SensitiveWordFilter.FilterResult r = filter.filter(
                "联系我 john.doe@example.com 或 13812345678，链接 https://example.com/foo");
        assertEquals(0, r.getSensitiveWords().size(),
                "邮箱/手机/URL 不算敏感词，只做 mask");
        assertTrue(r.getFilteredContent().contains("***"));
        assertFalse(r.getFilteredContent().contains("john.doe@example.com"));
        assertFalse(r.getFilteredContent().contains("13812345678"));
        assertFalse(r.getFilteredContent().contains("https://example.com/foo"));
    }

    @Test
    void customWord_shouldBeDetected() {
        filter.addSensitiveWord("违规词");
        assertTrue(filter.containsSensitiveWord("这是违规词的测试"));
        assertTrue(filter.filter("包含违规词的内容").isHasSensitiveWord());

        filter.removeSensitiveWord("违规词");
        assertFalse(filter.containsSensitiveWord("这是违规词的测试"));
    }

    @Test
    void nullAndEmpty_shouldBeSafe() {
        assertFalse(filter.filter(null).isHasSensitiveWord());
        assertFalse(filter.filter("").isHasSensitiveWord());
        assertEquals("", filter.filter("").getFilteredContent());
    }

    @Test
    void multipleSensitiveWords_allReported() {
        SensitiveWordFilter.FilterResult r = filter.filter("赌博 + 色情 + 毒品 内容");
        assertTrue(r.getSensitiveWords().contains("赌博"));
        assertTrue(r.getSensitiveWords().contains("色情"));
        assertTrue(r.getSensitiveWords().contains("毒品"));
        assertEquals(3, r.getSensitiveWords().size());
    }
}

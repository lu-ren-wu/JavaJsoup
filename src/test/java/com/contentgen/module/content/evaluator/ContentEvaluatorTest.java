package com.contentgen.module.content.evaluator;

import com.contentgen.module.content.evaluator.ContentEvaluator.EvaluationResult;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link ContentEvaluator#parseEvaluation(String)} 单元测试。
 *
 * <p>该方法负责从 AI 返回的文本中提取 JSON 并反序列化为评分。
 * 上游 AI 返回格式飘忽（可能带 {@code ```json} 包裹，可能混在前言后语里），
 * 是历史 bug 高发点，回归测试必须覆盖。
 */
class ContentEvaluatorTest {

    private final ContentEvaluator evaluator = new ContentEvaluator();

    @Test
    void cleanJson_parsesAllFields() {
        String text = "{\"readability\": 8.5, \"logic\": 7.0, \"density\": 9.0, "
                + "\"originality\": 6.5, \"platformFit\": 8.0, \"summary\": \"OK\"}";
        EvaluationResult r = evaluator.parseEvaluation(text);
        assertNotNull(r);
        assertEquals(8.5, r.getReadability(), 0.01);
        assertEquals(7.0, r.getLogic(), 0.01);
        assertEquals(9.0, r.getDensity(), 0.01);
        assertEquals(6.5, r.getOriginality(), 0.01);
        assertEquals(8.0, r.getPlatformFit(), 0.01);
        assertEquals("OK", r.getSummary());
        // 综合分 = 8.5*0.25 + 7.0*0.20 + 9.0*0.20 + 6.5*0.20 + 8.0*0.15 = 7.825
        assertEquals(7.825, r.getOverall(), 0.001);
        assertTrue(r.isQualified(), "综合分 7.825 >= 7.0 应合格");
    }

    @Test
    void jsonWrappedInCodeBlock_parses() {
        String text = "下面是评估结果：\n```json\n"
                + "{\"readability\": 9, \"logic\": 9, \"density\": 9, \"originality\": 9, "
                + "\"platformFit\": 9, \"summary\": \"good\"}\n```\n完";
        EvaluationResult r = evaluator.parseEvaluation(text);
        assertNotNull(r, "应当从 code block 中剥离 ```json 包裹再解析");
        assertEquals(9.0, r.getReadability(), 0.01);
        assertEquals("good", r.getSummary());
    }

    @Test
    void jsonWithProseAround_parsesByLastBrace() {
        // 真实场景：AI 偶尔在 JSON 前面放一段中文说明
        String text = "我已仔细评估：\n以下是评分——\n"
                + "{\"readability\": 6, \"logic\": 6, \"density\": 5, \"originality\": 7, "
                + "\"platformFit\": 6, \"summary\": \"中规中矩\"}\n如有疑问欢迎追问。";
        EvaluationResult r = evaluator.parseEvaluation(text);
        assertNotNull(r);
        assertEquals(6.0, r.getReadability(), 0.01);
        assertEquals("中规中矩", r.getSummary());
    }

    @Test
    void noJson_returnsNull() {
        assertNull(evaluator.parseEvaluation("纯文字没有任何 JSON"));
        assertNull(evaluator.parseEvaluation(""));
        assertNull(evaluator.parseEvaluation(null));
    }

    @Test
    void malformedJson_returnsNull() {
        // 故意把右括号换成右方括号
        String text = "{\"readability\": 8, \"logic\": 7]";
        assertNull(evaluator.parseEvaluation(text));
    }

    @Test
    void missingFields_defaultToFive() {
        // 缺字段时，getDouble 默认返回 5.0
        String text = "{\"summary\": \"only summary\"}";
        EvaluationResult r = evaluator.parseEvaluation(text);
        assertNotNull(r);
        assertEquals(5.0, r.getReadability(), 0.01);
        assertEquals(5.0, r.getLogic(), 0.01);
        assertEquals(5.0, r.getDensity(), 0.01);
        assertEquals(5.0, r.getOriginality(), 0.01);
        assertEquals(5.0, r.getPlatformFit(), 0.01);
        assertEquals("only summary", r.getSummary());
    }

    @Test
    void overallWeighting_isCorrect() {
        // 验证加权公式 readability*0.25 + logic*0.20 + density*0.20 + originality*0.20 + platformFit*0.15
        String text = "{\"readability\": 10, \"logic\": 10, \"density\": 10, "
                + "\"originality\": 10, \"platformFit\": 10, \"summary\": \"满分\"}";
        EvaluationResult r = evaluator.parseEvaluation(text);
        assertNotNull(r);
        assertEquals(10.0, r.getOverall(), 0.001);
        assertTrue(r.isQualified());
    }
}

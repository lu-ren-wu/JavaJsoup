package com.contentgen.controller;

import com.contentgen.common.result.Result;
import com.contentgen.module.content.evaluator.SeoAnalyzer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * SEO 分析 API。
 *
 * 提供内容搜索引擎优化的分析和建议功能，
 * 帮助运营团队写出更容易被百度等搜索引擎收录的内容。
 */
@RestController
@RequestMapping("/seo")
@Slf4j
public class SeoController {

    @Autowired
    private SeoAnalyzer seoAnalyzer;

    @PostMapping("/analyze")
    public Result<SeoAnalyzer.SeoReport> analyze(
            @RequestParam String title,
            @RequestParam String content,
            @RequestParam(required = false) String keywords) {
        List<String> keywordList = keywords != null && !keywords.isEmpty()
                ? Arrays.asList(keywords.split("[,，]"))
                : List.of();

        SeoAnalyzer.SeoReport report = seoAnalyzer.analyze(title, content, keywordList);
        return Result.success(report, "分析完成");
    }

    @PostMapping("/analyze/json")
    public Result<SeoAnalyzer.SeoReport> analyzeJson(@RequestBody Map<String, Object> request) {
        String title = (String) request.getOrDefault("title", "");
        String content = (String) request.getOrDefault("content", "");
        String keywordsStr = (String) request.getOrDefault("keywords", "");

        List<String> keywordList = !keywordsStr.isEmpty()
                ? Arrays.asList(keywordsStr.split("[,，]"))
                : List.of();

        SeoAnalyzer.SeoReport report = seoAnalyzer.analyze(title, content, keywordList);
        return Result.success(report, "分析完成");
    }
}

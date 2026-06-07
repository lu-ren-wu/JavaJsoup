package com.contentgen.module.content.evaluator;

import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Pattern;

/**
 * SEO 内容分析器。
 *
 * 分析内容的搜索引擎友好度，提供优化建议。
 * 适用于百度、搜狗等中文搜索引擎的排名因素。
 */
@Slf4j
@Component
public class SeoAnalyzer {

    /** 百度标题长度建议 */
    private static final int TITLE_MAX_LENGTH = 30;
    private static final int TITLE_MIN_LENGTH = 10;

    /** 关键词密度推荐范围(%) */
    private static final double KEYWORD_DENSITY_MIN = 0.5;
    private static final double KEYWORD_DENSITY_MAX = 3.0;

    /** 段落长度建议(字) */
    private static final int PARAGRAPH_MAX_LENGTH = 300;

    /**
     * 对内容进行全维度 SEO 分析。
     */
    public SeoReport analyze(String title, String content, List<String> keywords) {
        SeoReport report = new SeoReport();
        report.title = title;
        report.contentLength = content != null ? content.length() : 0;
        report.seoScore = 0;

        if (content == null || content.isEmpty()) {
            report.seoScore = 0;
            report.suggestions.add("内容为空");
            return report;
        }

        // 1. 标题分析
        analyzeTitle(title, report);

        // 2. 内容结构分析
        analyzeStructure(content, report);

        // 3. 关键词分析
        analyzeKeywords(content, keywords, report);

        // 4. 可读性分析
        analyzeReadability(content, report);

        // 综合评分
        report.seoScore = calculateOverallScore(report);
        report.overallGrade = gradeScore(report.seoScore);

        return report;
    }

    private void analyzeTitle(String title, SeoReport report) {
        if (title == null || title.isEmpty()) {
            report.titleScore = 0;
            report.suggestions.add("❌ 缺少标题");
            return;
        }

        int len = title.length();
        if (len < TITLE_MIN_LENGTH) {
            report.titleScore += 20;
            report.suggestions.add("⚠️ 标题过短 (" + len + "字)，建议 " + TITLE_MIN_LENGTH + "-" + TITLE_MAX_LENGTH + " 字");
        } else if (len > TITLE_MAX_LENGTH) {
            report.titleScore += 30;
            report.suggestions.add("⚠️ 标题过长 (" + len + "字)，百度可能截断显示，建议 ≤" + TITLE_MAX_LENGTH + " 字");
        } else {
            report.titleScore += 50;
        }

        // 检查是否含数字
        if (Pattern.compile("[0-9]").matcher(title).find()) {
            report.titleScore += 20;
        }

        // 检查是否含问号/感叹号（吸引点击）
        if (title.contains("?") || title.contains("？") || title.contains("!") || title.contains("！")) {
            report.titleScore += 15;
        }

        // 检查是否含关键词（简单判断）
        report.titleScore = Math.min(report.titleScore, 100);
    }

    private void analyzeStructure(String content, SeoReport report) {
        // 段落数
        String[] paragraphs = content.split("\n\n");
        int paraCount = paragraphs.length;
        report.paragraphCount = paraCount;

        if (paraCount < 3) {
            report.structureScore += 10;
            report.suggestions.add("⚠️ 段落数量偏少 (" + paraCount + "段)，建议 3-8 段");
        } else if (paraCount <= 8) {
            report.structureScore += 40;
        } else {
            report.structureScore += 30;
            report.suggestions.add("💡 段落较多 (" + paraCount + "段)，建议考虑增加小标题");
        }

        // 小标题检查
        boolean hasSubtitle = Pattern.compile("^#{1,4}\\s|^【.+】|^[一二三四五六七八九十]+、", Pattern.MULTILINE)
                .matcher(content).find();
        if (hasSubtitle) {
            report.structureScore += 30;
        } else if (paraCount >= 4) {
            report.suggestions.add("💡 建议使用小标题分段，提升阅读体验和SEO效果");
        }

        // 超长段落检测
        long longParas = Arrays.stream(paragraphs)
                .filter(p -> p.length() > PARAGRAPH_MAX_LENGTH).count();
        if (longParas > 0) {
            report.suggestions.add("💡 有 " + longParas + " 个段落超过 " + PARAGRAPH_MAX_LENGTH + " 字，建议拆分");
        }

        report.structureScore = Math.min(report.structureScore, 100);
    }

    private void analyzeKeywords(String content, List<String> keywords, SeoReport report) {
        if (keywords == null || keywords.isEmpty()) {
            report.keywordScore = 50; // 无关键词时给中值
            return;
        }

        int totalWords = content.length();
        if (totalWords == 0) return;

        for (String keyword : keywords) {
            int count = countOccurrences(content, keyword);
            if (count == 0) {
                report.suggestions.add("💡 关键词「" + keyword + "」未在正文中出现，建议自然融入");
                continue;
            }

            double density = (double) (count * keyword.length()) / totalWords * 100;
            report.keywordHits.put(keyword, count);
            report.keywordDensity.put(keyword, String.format("%.1f%%", density));

            if (density < KEYWORD_DENSITY_MIN) {
                report.suggestions.add("💡 关键词「" + keyword + "」出现 " + count + " 次(密度 " + String.format("%.1f", density) + "%)，建议适当增加");
            } else if (density > KEYWORD_DENSITY_MAX) {
                report.suggestions.add("⚠️ 关键词「" + keyword + "」出现过于频繁(" + count + "次)，建议减少避免堆砌");
            }
        }

        // 关键词评分：有至少一个关键词在合理密度范围内
        boolean hasGoodKeyword = report.keywordDensity.values().stream()
                .map(d -> d.replace("%", ""))
                .mapToDouble(Double::parseDouble)
                .anyMatch(d -> d >= KEYWORD_DENSITY_MIN && d <= KEYWORD_DENSITY_MAX);

        report.keywordScore = hasGoodKeyword ? 80 : 40;
    }

    private void analyzeReadability(String content, SeoReport report) {
        int len = content.length();
        int sentences = content.split("[。！？.!?]+").length;
        double avgSentenceLen = sentences > 0 ? (double) len / sentences : 0;

        // 平均句长建议 20-50 字
        if (avgSentenceLen < 15) {
            report.readabilityScore += 30;
            report.suggestions.add("💡 句子偏短，可适当增加复合句");
        } else if (avgSentenceLen <= 50) {
            report.readabilityScore += 50;
        } else {
            report.readabilityScore += 20;
            report.suggestions.add("💡 句子偏长(平均 " + String.format("%.0f", avgSentenceLen) + " 字)，建议适当拆分");
        }

        // 总长度
        if (len < 300) {
            report.readabilityScore += 10;
            report.suggestions.add("⚠️ 内容偏短 (" + len + "字)，建议 500 字以上");
        } else if (len < 500) {
            report.readabilityScore += 30;
        } else {
            report.readabilityScore += 50;
        }

        report.readabilityScore = Math.min(report.readabilityScore, 100);
    }

    private int calculateOverallScore(SeoReport report) {
        return (int) Math.round(
                report.titleScore * 0.30
                        + report.structureScore * 0.25
                        + report.keywordScore * 0.25
                        + report.readabilityScore * 0.20
        );
    }

    private String gradeScore(int score) {
        if (score >= 90) return "S";
        if (score >= 80) return "A";
        if (score >= 70) return "B";
        if (score >= 60) return "C";
        return "D";
    }

    private int countOccurrences(String text, String keyword) {
        if (keyword == null || keyword.isEmpty()) return 0;
        int count = 0, idx = 0;
        while ((idx = text.indexOf(keyword, idx)) != -1) {
            count++;
            idx += keyword.length();
        }
        return count;
    }

    // ============================================================
    //  分析报告
    // ============================================================

    @Data
    public static class SeoReport {
        private String title;
        private int contentLength;
        private int seoScore;
        private String overallGrade;
        private int titleScore;
        private int structureScore;
        private int keywordScore;
        private int readabilityScore;
        private int paragraphCount;
        private final Map<String, Integer> keywordHits = new LinkedHashMap<>();
        private final Map<String, String> keywordDensity = new LinkedHashMap<>();
        private final List<String> suggestions = new ArrayList<>();

        public String getTitle() { return title; }
        public int getContentLength() { return contentLength; }
        public int getSeoScore() { return seoScore; }
        public String getOverallGrade() { return overallGrade; }
        public int getTitleScore() { return titleScore; }
        public int getStructureScore() { return structureScore; }
        public int getKeywordScore() { return keywordScore; }
        public int getReadabilityScore() { return readabilityScore; }
        public int getParagraphCount() { return paragraphCount; }
        public Map<String, Integer> getKeywordHits() { return keywordHits; }
        public Map<String, String> getKeywordDensity() { return keywordDensity; }
        public List<String> getSuggestions() { return suggestions; }

        public Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("seoScore", seoScore);
            m.put("grade", overallGrade);
            m.put("titleScore", titleScore);
            m.put("structureScore", structureScore);
            m.put("keywordScore", keywordScore);
            m.put("readabilityScore", readabilityScore);
            m.put("keywordHits", keywordHits);
            m.put("keywordDensity", keywordDensity);
            m.put("suggestions", suggestions);
            return m;
        }
    }
}

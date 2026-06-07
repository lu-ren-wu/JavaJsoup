package com.contentgen.module.hotspot.filter;

import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Component
@Slf4j
public class KeywordExtractor {

    private static final Pattern CHINESE_PATTERN = Pattern.compile("[一-龥]+");
    private static final Pattern LONG_TAIL_PATTERN = Pattern.compile(".{2,6}");
    private static final int MIN_KEYWORD_LENGTH = 2;
    private static final int MAX_KEYWORD_LENGTH = 8;

    public List<String> extractFromText(String text) {
        List<String> keywords = new ArrayList<>();

        if (text == null || text.isEmpty()) {
            return keywords;
        }

        keywords.addAll(extractChineseKeywords(text));
        keywords.addAll(extractLongTailKeywords(text));

        return keywords.stream().distinct().limit(20).collect(Collectors.toList());
    }

    private List<String> extractChineseKeywords(String text) {
        List<String> keywords = new ArrayList<>();
        Matcher matcher = CHINESE_PATTERN.matcher(text);

        while (matcher.find()) {
            String word = matcher.group();
            if (word.length() >= MIN_KEYWORD_LENGTH && word.length() <= MAX_KEYWORD_LENGTH) {
                keywords.add(word);
            }
        }

        return keywords;
    }

    private List<String> extractLongTailKeywords(String text) {
        List<String> keywords = new ArrayList<>();
        String[] segments = text.split("[，,。.！!？?\\s]+");

        for (String segment : segments) {
            if (segment.length() >= 4 && segment.length() <= 20) {
                keywords.add(segment.trim());
            }
        }

        return keywords;
    }

    public List<String> expandKeywords(String keyword, int expandCount) {
        List<String> expanded = new ArrayList<>();
        expanded.add(keyword);

        List<String> suffixes = Arrays.asList(
            "技巧", "方法", "大全", "指南", "推荐",
            "排行", "测评", "体验", "对比", "盘点",
            "攻略", "教程", "详解", "解析", "精华"
        );

        List<String> prefixes = Arrays.asList(
            "最新", "热门", "TOP", "必看", "超实用",
            "强力", "超高", "顶级", "经典", "珍藏"
        );

        for (String suffix : suffixes) {
            if (expanded.size() >= expandCount) break;
            expanded.add(keyword + suffix);
        }

        for (String prefix : prefixes) {
            if (expanded.size() >= expandCount) break;
            expanded.add(prefix + keyword);
        }

        return expanded.stream().distinct().limit(expandCount).collect(Collectors.toList());
    }

    public KeywordResult analyzeKeyword(String keyword) {
        KeywordResult result = new KeywordResult();
        result.setKeyword(keyword);
        result.setLength(keyword.length());
        result.setChinese(CHINESE_PATTERN.matcher(keyword).matches());

        if (keyword.length() <= 4) {
            result.setType("短词");
        } else if (keyword.length() <= 8) {
            result.setType("中等词");
        } else {
            result.setType("长尾词");
        }

        return result;
    }

    @Data
    public static class KeywordResult {
        private String keyword;
        private int length;
        private boolean chinese;
        private String type;
    }
}
package com.contentgen.module.topic.source;

import java.util.List;

/**
 * 选题来源接口。
 *
 * 取代旧版"爬虫"的概念——不再主动从平台盗取内容，
 * 而是通过合法渠道获取创作灵感。
 *
 * 实现方式：
 * - ManualTopicSource: 运营人员手动输入
 * - ApiTopicSource: 对接新榜、百度指数等合法数据API
 * - AiRecommendSource: AI根据历史内容表现推荐选题
 */
public interface TopicSource {

    /** 来源类型标识 */
    String getSourceType();

    /**
     * 获取选题建议列表。
     * 返回的是"建议"，需要运营人员确认后才正式创建选题。
     */
    List<TopicSuggestion> getSuggestions(int count);

    /** 是否可用（API Key 是否有效等） */
    boolean isAvailable();

    /** 选题建议（待确认） */
    class TopicSuggestion {
        private String title;
        private String description;
        private String suggestedPlatform;
        private List<String> suggestedAngles;
        private List<String> keywords;
        private int heatScore;
        private String sourceType;

        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        public String getDescription() { return description; }
        public void setDescription(String d) { this.description = d; }
        public String getSuggestedPlatform() { return suggestedPlatform; }
        public void setSuggestedPlatform(String p) { this.suggestedPlatform = p; }
        public List<String> getSuggestedAngles() { return suggestedAngles; }
        public void setSuggestedAngles(List<String> a) { this.suggestedAngles = a; }
        public List<String> getKeywords() { return keywords; }
        public void setKeywords(List<String> k) { this.keywords = k; }
        public int getHeatScore() { return heatScore; }
        public void setHeatScore(int h) { this.heatScore = h; }
        public String getSourceType() { return sourceType; }
        public void setSourceType(String s) { this.sourceType = s; }
    }
}

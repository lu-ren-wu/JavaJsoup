package com.contentgen.module.analytics;

import com.contentgen.entity.Content;
import com.contentgen.repository.ContentRepository;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 内容效果追踪器。
 *
 * 追踪每篇内容的发布后表现，帮助运营团队识别：
 * - 什么类型的主题表现最好
 * - 哪个平台的用户互动最高
 * - 什么时间段发布效果最佳
 * - 什么风格的写作手法最受欢迎
 *
 * 核心指标：阅读量 | 点赞率 | 评论率 | 转化率 | 收益
 */
@Slf4j
@Component
public class PerformanceTracker {

    @Autowired
    private ContentRepository contentRepository;

    /**
     * 获取某篇内容的详细效果数据。
     */
    public ContentPerformance getPerformance(Long contentId) {
        return contentRepository.findById(contentId)
                .map(this::calculatePerformance)
                .orElse(null);
    }

    /**
     * 获取某个平台的整体内容效果概览。
     */
    public PlatformOverview getPlatformOverview(String platform, int days) {
        LocalDateTime since = LocalDateTime.now().minusDays(days);
        List<Content> contents = contentRepository.findByPlatformAndCreatedAtAfter(platform, since);

        PlatformOverview overview = new PlatformOverview();
        overview.platform = platform;
        overview.period = days + "天";
        overview.totalArticles = contents.size();

        if (contents.isEmpty()) return overview;

        overview.totalViews = sumInt(contents, Content::getViewCount);
        overview.totalLikes = sumInt(contents, Content::getLikeCount);
        overview.totalComments = sumInt(contents, Content::getCommentCount);
        overview.totalRevenue = sumDouble(contents, Content::getRewardAmount);

        overview.avgViewsPerArticle = contents.size() > 0 ? overview.totalViews / contents.size() : 0;
        overview.avgLikeRate = overview.totalViews > 0
                ? (double) overview.totalLikes / overview.totalViews * 100 : 0;

        // 找到最佳表现内容
        overview.topArticle = contents.stream()
                .max(Comparator.comparingInt(c -> c.getViewCount() != null ? c.getViewCount() : 0))
                .map(Content::getTitle).orElse(null);

        // 按周聚合
        Map<LocalDate, Integer> viewsByWeek = new TreeMap<>();
        for (Content c : contents) {
            if (c.getCreatedAt() != null && c.getViewCount() != null) {
                LocalDate weekStart = c.getCreatedAt().toLocalDate().with(java.time.DayOfWeek.MONDAY);
                viewsByWeek.merge(weekStart, c.getViewCount(), Integer::sum);
            }
        }
        overview.viewsTrend = viewsByWeek;

        return overview;
    }

    /**
     * 获取最佳内容 Top N。
     */
    public List<Content> getTopPerforming(int limit, String sortBy) {
        List<Content> all = contentRepository.findAll();
        Comparator<Content> cmp;

        if ("view".equals(sortBy)) {
            cmp = Comparator.comparingInt(c -> c.getViewCount() != null ? c.getViewCount() : 0);
        } else if ("like".equals(sortBy)) {
            cmp = Comparator.comparingInt(c -> c.getLikeCount() != null ? c.getLikeCount() : 0);
        } else if ("reward".equals(sortBy)) {
            cmp = Comparator.comparingDouble(c -> c.getRewardAmount() != null ? c.getRewardAmount() : 0);
        } else {
            cmp = Comparator.comparingLong(Content::getId);
        }

        return all.stream()
                .sorted(cmp.reversed())
                .limit(limit)
                .collect(Collectors.toList());
    }

    // ============================================================
    //  内部
    // ============================================================

    private ContentPerformance calculatePerformance(Content content) {
        ContentPerformance p = new ContentPerformance();
        p.contentId = content.getId();
        p.title = content.getTitle();
        p.platform = content.getPlatform();
        p.views = content.getViewCount() != null ? content.getViewCount() : 0;
        p.likes = content.getLikeCount() != null ? content.getLikeCount() : 0;
        p.comments = content.getCommentCount() != null ? content.getCommentCount() : 0;
        p.revenue = content.getRewardAmount() != null ? content.getRewardAmount() : 0;
        p.likeRate = p.views > 0 ? (double) p.likes / p.views * 100 : 0;
        p.commentRate = p.views > 0 ? (double) p.comments / p.views * 100 : 0;
        return p;
    }

    private int sumInt(List<Content> list, java.util.function.ToIntFunction<Content> fn) {
        return list.stream().mapToInt(fn).sum();
    }

    private double sumDouble(List<Content> list, java.util.function.ToDoubleFunction<Content> fn) {
        return list.stream().mapToDouble(fn).sum();
    }

    // ============================================================
    //  数据类
    // ============================================================

    @Data
    public static class ContentPerformance {
        private Long contentId;
        private String title;
        private String platform;
        private int views;
        private int likes;
        private int comments;
        private double revenue;
        private double likeRate;
        private double commentRate;
    }

    @Data
    public static class PlatformOverview {
        private String platform;
        private String period;
        private int totalArticles;
        private long totalViews;
        private long totalLikes;
        private long totalComments;
        private double totalRevenue;
        private long avgViewsPerArticle;
        private double avgLikeRate;
        private String topArticle;
        private Map<LocalDate, Integer> viewsTrend = new TreeMap<>();
    }
}

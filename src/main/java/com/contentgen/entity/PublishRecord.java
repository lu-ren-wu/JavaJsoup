package com.contentgen.entity;

import javax.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;

import java.time.LocalDateTime;

@Entity
@Table(name = "tb_publish_record")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PublishRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "content_id")
    private Long contentId;

    @Column(nullable = false, length = 50)
    private String platform;

    @Column(length = 200)
    private String title;

    @Column(name = "article_id", length = 100)
    private String articleId;

    @Column(name = "article_url", length = 500)
    private String articleUrl;

    @Column(length = 20)
    private String status;

    @Column(name = "publish_time")
    private LocalDateTime publishTime;

    @Column(name = "scheduled_time")
    private LocalDateTime scheduledTime;

    @Column(length = 50)
    private String accountId;

    @Column(name = "view_count")
    private Integer viewCount;

    @Column(name = "like_count")
    private Integer likeCount;

    @Column(name = "comment_count")
    private Integer commentCount;

    @Column(name = "forward_count")
    private Integer forwardCount;

    @Column(name = "reward_amount")
    private Double rewardAmount;

    @Column(name = "error_message", length = 500)
    private String errorMessage;

    @Column(name = "media_type", length = 20)
    private String mediaType;

    @Column(name = "video_path", length = 500)
    private String videoPath;

    @Column(name = "video_duration")
    private Integer videoDuration;

    @Column(name = "video_size")
    private Long videoSize;

    @Column(name = "video_width")
    private Integer videoWidth;

    @Column(name = "video_height")
    private Integer videoHeight;

    @Column(name = "cover_url", length = 500)
    private String coverUrl;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (viewCount == null) viewCount = 0;
        if (likeCount == null) likeCount = 0;
        if (commentCount == null) commentCount = 0;
        if (forwardCount == null) forwardCount = 0;
        if (rewardAmount == null) rewardAmount = 0.0;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
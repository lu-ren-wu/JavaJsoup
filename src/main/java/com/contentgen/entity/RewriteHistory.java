package com.contentgen.entity;

import lombok.Data;
import javax.persistence.*;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "tb_rewrite_history", indexes = {
        @Index(name = "idx_content_created", columnList = "content_id, created_at")
})
public class RewriteHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "content_id", nullable = false)
    private Long contentId;

    @Column(name = "rewrite_type", nullable = false, length = 20)
    private String rewriteType;

    @Column(length = 2000)
    private String feedback;

    @Column(name = "old_title", length = 500)
    private String oldTitle;

    @Column(columnDefinition = "TEXT")
    private String oldBody;

    @Column(name = "new_title", length = 500)
    private String newTitle;

    @Column(columnDefinition = "TEXT")
    private String newBody;

    @Column(name = "quality_score")
    private Double qualityScore;

    @Column(name = "seo_score")
    private Integer seoScore;

    @Column(name = "safety_passed")
    private Boolean safetyPassed;

    @Column(name = "qualified")
    private Boolean qualified;

    @Column(length = 20)
    private String status;

    @Column(columnDefinition = "TEXT")
    private String changes;

    @Column(name = "error_message", length = 2000)
    private String errorMessage;

    @Column(name = "duration_ms")
    private Long durationMs;

    @Column(length = 50)
    private String operator;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}

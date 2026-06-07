package com.contentgen.entity;

import javax.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;

import java.time.LocalDateTime;

@Entity
@Table(name = "tb_platform_account")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PlatformAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String platform;

    @Column(name = "account_name", length = 100)
    private String accountName;

    @Column(name = "account_id", length = 100)
    private String accountId;

    @Column(length = 200)
    private String appId;

    @Column(length = 500)
    private String appSecret;

    @Column(columnDefinition = "TEXT")
    private String cookie;

    @Column(name = "access_token", length = 500)
    private String accessToken;

    @Column(name = "refresh_token", length = 500)
    private String refreshToken;

    @Column(name = "token_expire_time")
    private LocalDateTime tokenExpireTime;

    @Column(length = 50)
    private String status;

    @Column(name = "is_default")
    private Boolean isDefault;

    @Column(name = "bind_proxy", length = 100)
    private String bindProxy;

    @Column(name = "total_publish_count")
    private Integer totalPublishCount;

    @Column(name = "total_view_count")
    private Long totalViewCount;

    @Column(name = "total_like_count")
    private Long totalLikeCount;

    @Column(name = "total_reward")
    private Double totalReward;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (isDefault == null) isDefault = false;
        if (totalPublishCount == null) totalPublishCount = 0;
        if (totalViewCount == null) totalViewCount = 0L;
        if (totalLikeCount == null) totalLikeCount = 0L;
        if (totalReward == null) totalReward = 0.0;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
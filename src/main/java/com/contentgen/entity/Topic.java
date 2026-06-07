package com.contentgen.entity;

import lombok.Data;

import javax.persistence.*;
import java.time.LocalDateTime;

/**
 * 选题实体。
 *
 * 运营人员创建选题，AI 据此生成内容。
 * 取代旧版从平台爬取热点的模式。
 */
@Entity
@Table(name = "tb_topic")
@Data
public class Topic {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 选题标题 */
    @Column(nullable = false, length = 200)
    private String title;

    /** 选题描述/背景 */
    @Column(columnDefinition = "TEXT")
    private String description;

    /** 目标平台 */
    @Column(length = 50)
    private String targetPlatform;

    /** 内容方向/角度 */
    @Column(length = 500)
    private String angles;

    /** 关键词 */
    @Column(length = 500)
    private String keywords;

    /** 来源类型: MANUAL / API_SUGGEST / AI_RECOMMEND */
    @Column(length = 30)
    private String sourceType;

    /** 状态: DRAFT / ASSIGNED / GENERATED / PUBLISHED / ARCHIVED */
    @Column(length = 20)
    private String status;

    /** 创建人 */
    @Column(length = 100)
    private String creator;

    /** 热力值(0-100，用于优先级排序) */
    @Column(nullable = false)
    private Integer heatScore;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (heatScore == null) heatScore = 50;
        if (status == null) status = "DRAFT";
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}

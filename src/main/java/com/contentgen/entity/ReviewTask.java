package com.contentgen.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 内容审核任务实体。
 *
 * <p>一条 Content 对应一条 ReviewTask 记录（{@code contentId} 唯一），
 * 承担原本散落在内存中的审核状态机和审计字段。
 *
 * <p>原 ReviewWorkflowService 内部类（{@code ReviewTask}/{@code AutoCheckResult}）
 * 已替换为本实体的字段。
 */
@Entity
@Table(name = "tb_review_task",
        uniqueConstraints = @UniqueConstraint(name = "uk_review_content_id", columnNames = "content_id"))
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReviewTask {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 关联的内容 ID（唯一） */
    @Column(name = "content_id", nullable = false)
    private Long contentId;

    @Column(length = 200)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(length = 32, nullable = false)
    private ReviewStatus status;

    @Column(name = "submit_time")
    private LocalDateTime submitTime;

    // ---- 自动检查结果（仅保留评分，详情不再持久化） ----
    @Column(name = "auto_check_passed")
    private Boolean autoCheckPassed;

    @Column(name = "quality_score")
    private Double qualityScore;

    @Column(name = "seo_score")
    private Integer seoScore;

    @Column(name = "safety_passed")
    private Boolean safetyPassed;

    // ---- 人工审核 ----
    @Column(length = 100)
    private String reviewer;

    @Column(name = "review_time")
    private LocalDateTime reviewTime;

    @ElementCollection
    @CollectionTable(name = "tb_review_final_edit",
            joinColumns = @JoinColumn(name = "review_task_id"))
    @Column(name = "edit_note", length = 500)
    @Builder.Default
    private List<String> finalEdits = new ArrayList<>();

    @Column(name = "rejection_reason", length = 1000)
    private String rejectionReason;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "rejected_at")
    private LocalDateTime rejectedAt;

    public enum ReviewStatus {
        AUTO_CHECKING,   // 自动检查中
        AUTO_FAILED,     // 自动检查未通过
        PENDING_REVIEW,  // 等待人工审核
        APPROVED,        // 审核通过
        REJECTED         // 审核打回
    }

    public String getStatusLabel() {
        if (status == null) return "未知";
        switch (status) {
            case AUTO_CHECKING:  return "自动检查中";
            case AUTO_FAILED:    return "自动检查未通过";
            case PENDING_REVIEW: return "待人工审核";
            case APPROVED:       return "审核通过";
            case REJECTED:       return "已打回";
            default:             return "未知";
        }
    }
}

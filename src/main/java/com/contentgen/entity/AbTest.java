package com.contentgen.entity;

import lombok.Data;
import javax.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Entity
@Table(name = "tb_ab_test", indexes = {
        @Index(name = "idx_status_created", columnList = "status, created_at")
})
public class AbTest {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "test_id", nullable = false, unique = true, length = 50)
    private String testId;

    @Column(nullable = false, length = 500)
    private String topic;

    @Column(length = 50)
    private String platform;

    @Column(name = "test_type", length = 30)
    private String testType;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "concluded_at")
    private LocalDateTime concludedAt;

    @Column(name = "winner_index")
    private Integer winnerIndex;

    @Column(name = "winner_score")
    private Double winnerScore;

    @Column(length = 50)
    private String operator;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}

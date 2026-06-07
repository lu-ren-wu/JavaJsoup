package com.contentgen.entity;

import lombok.Data;
import javax.persistence.*;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "tb_ab_test_variant", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"test_id", "variant_index"})
})
public class AbTestVariant {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "test_id", nullable = false, length = 50)
    private String testId;

    @Column(name = "variant_index", nullable = false)
    private Integer variantIndex;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "content_id")
    private Long contentId;

    @Column(name = "article_id", length = 100)
    private String articleId;

    @Column(name = "article_url", length = 500)
    private String articleUrl;

    @Column(nullable = false)
    private Integer views = 0;

    @Column(nullable = false)
    private Integer likes = 0;

    @Column(nullable = false)
    private Integer comments = 0;

    @Column(nullable = false)
    private Double revenue = 0.0;

    @Column(name = "last_update")
    private LocalDateTime lastUpdate;

    public double getCompositeScore() {
        return (views != null ? views : 0) * 0.4
             + (likes != null ? likes : 0) * 5
             + (comments != null ? comments : 0) * 3
             + (revenue != null ? revenue : 0) * 10;
    }
}

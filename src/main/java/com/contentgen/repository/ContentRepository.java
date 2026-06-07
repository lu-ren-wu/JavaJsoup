package com.contentgen.repository;

import com.contentgen.entity.Content;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface ContentRepository extends JpaRepository<Content, Long>, JpaSpecificationExecutor<Content> {

    List<Content> findByPlatform(String platform);

    List<Content> findByStatus(String status);

    List<Content> findByPlatformAndStatus(String platform, String status);

    @Query("SELECT c FROM Content c WHERE c.createdAt >= :startTime AND c.createdAt <= :endTime")
    List<Content> findByCreatedAtBetween(@Param("startTime") LocalDateTime startTime, @Param("endTime") LocalDateTime endTime);

    @Query("SELECT c FROM Content c WHERE c.platform = :platform AND c.createdAt >= :startTime")
    List<Content> findByPlatformAndCreatedAtAfter(@Param("platform") String platform, @Param("startTime") LocalDateTime startTime);

    @Query("SELECT c FROM Content c ORDER BY c.viewCount DESC")
    List<Content> findTopByViewCount();

    @Query("SELECT c FROM Content c WHERE c.platform = :platform ORDER BY c.viewCount DESC")
    List<Content> findTopByPlatform(@Param("platform") String platform);

    @Query("SELECT SUM(c.viewCount) FROM Content c WHERE c.platform = :platform")
    Long sumViewCountByPlatform(@Param("platform") String platform);

    @Query("SELECT SUM(c.rewardAmount) FROM Content c WHERE c.platform = :platform")
    Double sumRewardByPlatform(@Param("platform") String platform);
}
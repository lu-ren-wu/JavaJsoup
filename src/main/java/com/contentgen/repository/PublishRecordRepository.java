package com.contentgen.repository;

import com.contentgen.entity.PublishRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface PublishRecordRepository extends JpaRepository<PublishRecord, Long> {

    List<PublishRecord> findByPlatform(String platform);

    List<PublishRecord> findByStatus(String status);

    List<PublishRecord> findByContentId(Long contentId);

    @Query("SELECT p FROM PublishRecord p WHERE p.publishTime >= :startTime AND p.publishTime <= :endTime")
    List<PublishRecord> findByPublishTimeBetween(@Param("startTime") LocalDateTime startTime, @Param("endTime") LocalDateTime endTime);

    @Query("SELECT p FROM PublishRecord p WHERE p.platform = :platform AND p.status = :status")
    List<PublishRecord> findByPlatformAndStatus(@Param("platform") String platform, @Param("status") String status);

    @Query("SELECT p FROM PublishRecord p WHERE p.scheduledTime IS NOT NULL AND p.scheduledTime > :now AND p.status = 'pending'")
    List<PublishRecord> findPendingScheduledTasks(@Param("now") LocalDateTime now);

    @Query("SELECT SUM(p.viewCount) FROM PublishRecord p WHERE p.platform = :platform")
    Long sumViewCountByPlatform(@Param("platform") String platform);

    @Query("SELECT SUM(p.rewardAmount) FROM PublishRecord p WHERE p.platform = :platform")
    Double sumRewardByPlatform(@Param("platform") String platform);

    @Query("SELECT COUNT(p) FROM PublishRecord p WHERE p.platform = :platform AND p.status = 'success'")
    Long countSuccessByPlatform(@Param("platform") String platform);
}
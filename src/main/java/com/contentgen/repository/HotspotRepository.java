package com.contentgen.repository;

import com.contentgen.entity.Hotspot;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface HotspotRepository extends JpaRepository<Hotspot, Long> {

    List<Hotspot> findByPlatform(String platform);

    List<Hotspot> findByStatus(String status);

    List<Hotspot> findByPlatformAndStatus(String platform, String status);

    @Query("SELECT h FROM Hotspot h WHERE h.crawlTime >= :startTime AND h.crawlTime <= :endTime")
    List<Hotspot> findByCrawlTimeBetween(@Param("startTime") LocalDateTime startTime, @Param("endTime") LocalDateTime endTime);

    @Query("SELECT h FROM Hotspot h WHERE h.platform = :platform AND h.crawlTime >= :startTime ORDER BY h.heatScore DESC")
    List<Hotspot> findHotByPlatformAndTime(@Param("platform") String platform, @Param("startTime") LocalDateTime startTime);

    @Query("SELECT h FROM Hotspot h ORDER BY h.heatScore DESC")
    List<Hotspot> findTopByHeatScore();

    @Query("SELECT COUNT(h) FROM Hotspot h WHERE h.platform = :platform AND h.crawlTime >= :startTime")
    long countByPlatformAndTime(@Param("platform") String platform, @Param("startTime") LocalDateTime startTime);

    /**
     * 按平台 / 状态组合过滤并分页（任一参数为 null 则忽略该条件）。
     */
    @Query("SELECT h FROM Hotspot h " +
           "WHERE (:platform IS NULL OR h.platform = :platform) " +
           "  AND (:status   IS NULL OR h.status   = :status)")
    Page<Hotspot> findByFilters(@Param("platform") String platform,
                                @Param("status")   String status,
                                Pageable pageable);
}

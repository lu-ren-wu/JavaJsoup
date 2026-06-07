package com.contentgen.repository;

import com.contentgen.entity.SystemConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface SystemConfigRepository extends JpaRepository<SystemConfig, Long> {

    Optional<SystemConfig> findByConfigKey(String configKey);

    boolean existsByConfigKey(String configKey);

    List<SystemConfig> findByGroupNameOrderBySortOrderAsc(String groupName);

    List<SystemConfig> findByIsAdvancedFalseOrderByGroupNameAscSortOrderAsc();

    @Query("SELECT MAX(s.updatedAt) FROM SystemConfig s")
    Optional<LocalDateTime> findMaxUpdatedAt();
}

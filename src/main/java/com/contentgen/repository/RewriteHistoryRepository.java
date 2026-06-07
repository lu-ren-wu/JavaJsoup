package com.contentgen.repository;

import com.contentgen.entity.RewriteHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface RewriteHistoryRepository extends JpaRepository<RewriteHistory, Long> {
    List<RewriteHistory> findByContentIdOrderByCreatedAtDesc(Long contentId);
}

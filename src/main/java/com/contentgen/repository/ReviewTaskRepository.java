package com.contentgen.repository;

import com.contentgen.entity.ReviewTask;
import com.contentgen.entity.ReviewTask.ReviewStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReviewTaskRepository extends JpaRepository<ReviewTask, Long> {

    Optional<ReviewTask> findByContentId(Long contentId);

    List<ReviewTask> findByStatus(ReviewStatus status);

    List<ReviewTask> findByStatusOrderBySubmitTimeDesc(ReviewStatus status);
}

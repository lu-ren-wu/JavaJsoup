package com.contentgen.repository;

import com.contentgen.entity.Topic;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TopicRepository extends JpaRepository<Topic, Long> {
    List<Topic> findByStatus(String status);
    List<Topic> findByTargetPlatform(String platform);
    List<Topic> findByStatusAndTargetPlatform(String status, String platform);
}

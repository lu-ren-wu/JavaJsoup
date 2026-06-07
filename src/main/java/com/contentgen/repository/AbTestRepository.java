package com.contentgen.repository;

import com.contentgen.entity.AbTest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface AbTestRepository extends JpaRepository<AbTest, Long> {
    Optional<AbTest> findByTestId(String testId);
    List<AbTest> findByStatus(String status);

    @Query("SELECT a FROM AbTest a WHERE a.status = 'RUNNING' ORDER BY a.createdAt DESC")
    List<AbTest> findRunningTests();

    @Modifying
    @Query("UPDATE AbTest a SET a.status = 'CONCLUDED', a.concludedAt = :concludedAt, " +
           "a.winnerIndex = :winnerIndex, a.winnerScore = :winnerScore WHERE a.testId = :testId")
    int concludeTest(@Param("testId") String testId,
                     @Param("concludedAt") LocalDateTime concludedAt,
                     @Param("winnerIndex") Integer winnerIndex,
                     @Param("winnerScore") Double winnerScore);
}

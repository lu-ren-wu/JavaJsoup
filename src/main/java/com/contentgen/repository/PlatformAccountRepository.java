package com.contentgen.repository;

import com.contentgen.entity.PlatformAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface PlatformAccountRepository extends JpaRepository<PlatformAccount, Long> {

    Optional<PlatformAccount> findByPlatformAndAccountId(String platform, String accountId);

    Optional<PlatformAccount> findFirstByPlatformAndIsDefaultTrue(String platform);

    List<PlatformAccount> findByPlatformAndStatus(String platform, String status);

    @Query("SELECT a FROM PlatformAccount a WHERE a.tokenExpireTime IS NOT NULL " +
           "AND a.tokenExpireTime <= :threshold")
    List<PlatformAccount> findExpiringTokens(@Param("threshold") LocalDateTime threshold);

    @Modifying
    @Query("UPDATE PlatformAccount a SET a.accessToken = :token, " +
           "a.tokenExpireTime = :expireTime, a.updatedAt = CURRENT_TIMESTAMP " +
           "WHERE a.id = :id")
    int updateAccessToken(@Param("id") Long id,
                          @Param("token") String token,
                          @Param("expireTime") LocalDateTime expireTime);
}

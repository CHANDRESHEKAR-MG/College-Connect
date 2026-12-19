package com.collegeconnect.repository;

import com.collegeconnect.entity.StudentPasswordResetToken;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StudentPasswordResetTokenRepository extends JpaRepository<StudentPasswordResetToken, Long> {

    List<StudentPasswordResetToken> findByAccount_IdAndUsedAtIsNullAndExpiresAtAfter(
            Long accountId, Instant now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select token from StudentPasswordResetToken token where token.tokenHash = :tokenHash")
    Optional<StudentPasswordResetToken> findByTokenHashForUpdate(@Param("tokenHash") String tokenHash);
}

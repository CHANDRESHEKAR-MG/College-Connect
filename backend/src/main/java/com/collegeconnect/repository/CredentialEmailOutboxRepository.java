package com.collegeconnect.repository;

import com.collegeconnect.entity.CredentialEmailOutbox;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CredentialEmailOutboxRepository extends JpaRepository<CredentialEmailOutbox, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select event from CredentialEmailOutbox event
            where event.status = 'PENDING'
              and (event.nextAttemptAt is null or event.nextAttemptAt <= :now)
            order by event.createdAt
            """)
    List<CredentialEmailOutbox> findNextAvailableForUpdate(
            @Param("now") Instant now, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select event from CredentialEmailOutbox event
            where event.status = 'SENDING' and event.leaseUntil <= :now
            order by event.createdAt
            """)
    List<CredentialEmailOutbox> findExpiredSendingForUpdate(
            @Param("now") Instant now, Pageable pageable);

    List<CredentialEmailOutbox> findByStudent_IdOrderByCreatedAtDesc(Long studentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select event from CredentialEmailOutbox event
            where event.student.id = :studentId and event.status in ('PENDING', 'SENDING')
            """)
    List<CredentialEmailOutbox> findPendingForStudentForUpdate(@Param("studentId") Long studentId);
}

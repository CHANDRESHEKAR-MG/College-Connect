package com.collegeconnect.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "credential_email_outbox")
public class CredentialEmailOutbox extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private StudentProfile student;

    @Column(name = "encrypted_payload", nullable = false, length = 2000)
    private String encryptedPayload;

    @Column(name = "email_type", nullable = false, length = 30)
    private String emailType;

    @Column(name = "idempotency_key", nullable = false, unique = true, length = 64)
    private String idempotencyKey;

    @Column(nullable = false, length = 30)
    private String status;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Column(name = "next_attempt_at")
    private Instant nextAttemptAt;

    @Column(name = "lease_until")
    private Instant leaseUntil;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected CredentialEmailOutbox() {
    }

    public CredentialEmailOutbox(
            StudentProfile student,
            String encryptedPayload,
            String emailType,
            String idempotencyKey,
            Instant now) {
        this.student = student;
        this.encryptedPayload = encryptedPayload;
        this.emailType = emailType;
        this.idempotencyKey = idempotencyKey;
        this.status = "PENDING";
        this.nextAttemptAt = now;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public StudentProfile getStudent() {
        return student;
    }

    public String getEncryptedPayload() {
        return encryptedPayload;
    }

    public String getEmailType() {
        return emailType;
    }

    public String getStatus() {
        return status;
    }

    public int getAttemptCount() {
        return attemptCount;
    }

    public Instant getLeaseUntil() {
        return leaseUntil;
    }

    public Instant getNextAttemptAt() {
        return nextAttemptAt;
    }

    public void claim(Instant leaseUntil, Instant now) {
        status = "SENDING";
        attemptCount++;
        this.leaseUntil = leaseUntil;
        nextAttemptAt = null;
        updatedAt = now;
    }

    public void markSent(Instant now) {
        status = "SENT";
        encryptedPayload = "";
        leaseUntil = null;
        nextAttemptAt = null;
        updatedAt = now;
        student.setOnboardingEmailStatus("SENT");
    }

    public void markRetry(Instant retryAt, Instant now) {
        status = "PENDING";
        leaseUntil = null;
        nextAttemptAt = retryAt;
        updatedAt = now;
    }

    public void markFailed(Instant now) {
        status = "FAILED";
        encryptedPayload = "";
        leaseUntil = null;
        nextAttemptAt = null;
        updatedAt = now;
        student.setOnboardingEmailStatus("FAILED");
    }

    public void recoverExpiredLease(Instant now) {
        status = "PENDING";
        leaseUntil = null;
        nextAttemptAt = now;
        updatedAt = now;
    }

    public void cancel(Instant now) {
        status = "CANCELLED";
        encryptedPayload = "";
        leaseUntil = null;
        nextAttemptAt = null;
        updatedAt = now;
    }
}

package com.collegeconnect.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "student_password_reset")
public class StudentPasswordResetToken extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false)
    private UserAccount account;

    @Column(
            name = "token_hash",
            nullable = false,
            unique = true,
            length = 64,
            columnDefinition = "CHAR(64)")
    private String tokenHash;

    @Column(name = "credential_version", nullable = false)
    private long credentialVersion;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "used_at")
    private Instant usedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected StudentPasswordResetToken() {
    }

    public StudentPasswordResetToken(
            UserAccount account,
            String tokenHash,
            long credentialVersion,
            Instant expiresAt,
            Instant createdAt) {
        this.account = account;
        this.tokenHash = tokenHash;
        this.credentialVersion = credentialVersion;
        this.expiresAt = expiresAt;
        this.createdAt = createdAt;
    }

    public UserAccount getAccount() {
        return account;
    }

    public long getCredentialVersion() {
        return credentialVersion;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getUsedAt() {
        return usedAt;
    }

    public void markUsed(Instant now) {
        usedAt = now;
    }
}

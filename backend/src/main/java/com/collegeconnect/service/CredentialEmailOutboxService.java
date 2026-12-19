package com.collegeconnect.service;

import com.collegeconnect.entity.CredentialEmailOutbox;
import com.collegeconnect.entity.StudentProfile;
import com.collegeconnect.repository.CredentialEmailOutboxRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CredentialEmailOutboxService {

    private static final int MAX_ATTEMPTS = 5;
    private final CredentialEmailOutboxRepository repository;
    private final CredentialEncryptionService encryptionService;

    public CredentialEmailOutboxService(
            CredentialEmailOutboxRepository repository,
            CredentialEncryptionService encryptionService) {
        this.repository = repository;
        this.encryptionService = encryptionService;
    }

    @Transactional
    public void queue(StudentProfile student, String temporaryPassword) {
        if (!encryptionService.isConfigured()) {
            student.setOnboardingEmailStatus("UNAVAILABLE");
            return;
        }
        repository.save(new CredentialEmailOutbox(
                student,
                encryptionService.encrypt(temporaryPassword),
                "ONBOARDING",
                UUID.randomUUID().toString(),
                Instant.now()));
        student.setOnboardingEmailStatus("PENDING");
    }

    @Transactional
    public void queuePasswordReset(StudentProfile student, String resetToken) {
        if (!encryptionService.isConfigured()) {
            student.setOnboardingEmailStatus("UNAVAILABLE");
            return;
        }
        repository.save(new CredentialEmailOutbox(
                student,
                encryptionService.encrypt(resetToken),
                "PASSWORD_RESET",
                UUID.randomUUID().toString(),
                Instant.now()));
        student.setOnboardingEmailStatus("PENDING");
    }

    @Transactional
    public void cancelPending(Long studentId) {
        Instant now = Instant.now();
        repository.findPendingForStudentForUpdate(studentId).forEach(event -> event.cancel(now));
    }

    @Transactional
    public Optional<CredentialEmailClaim> claimNext() {
        Instant now = Instant.now();
        List<CredentialEmailOutbox> expired =
                repository.findExpiredSendingForUpdate(now, PageRequest.of(0, 20));
        expired.forEach(event -> event.recoverExpiredLease(now));

        List<CredentialEmailOutbox> available =
                repository.findNextAvailableForUpdate(now, PageRequest.of(0, 1));
        if (available.isEmpty()) {
            return Optional.empty();
        }
        CredentialEmailOutbox event = available.get(0);
        event.claim(now.plusSeconds(120), now);
        return Optional.of(new CredentialEmailClaim(
                event.getId(),
                event.getStudent().getCollegeEmail(),
                event.getStudent().getDisplayName(),
                event.getStudent().getCollegeIdentifier(),
                event.getEmailType(),
                event.getEncryptedPayload(),
                event.getAttemptCount()));
    }

    @Transactional
    public void markSent(Long eventId) {
        CredentialEmailOutbox event = repository.findById(eventId)
                .orElseThrow(() -> new IllegalStateException("Credential email event no longer exists"));
        event.markSent(Instant.now());
    }

    @Transactional
    public void markFailed(Long eventId) {
        CredentialEmailOutbox event = repository.findById(eventId)
                .orElseThrow(() -> new IllegalStateException("Credential email event no longer exists"));
        Instant now = Instant.now();
        if (event.getAttemptCount() >= MAX_ATTEMPTS) {
            event.markFailed(now);
            return;
        }
        long backoffSeconds = Math.min(3600, 30L << Math.min(event.getAttemptCount() - 1, 7));
        event.markRetry(now.plusSeconds(backoffSeconds), now);
    }

    @Transactional
    public void markPermanentlyFailed(Long eventId) {
        CredentialEmailOutbox event = repository.findById(eventId)
                .orElseThrow(() -> new IllegalStateException("Credential email event no longer exists"));
        event.markFailed(Instant.now());
    }
}

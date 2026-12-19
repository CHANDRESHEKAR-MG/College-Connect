package com.collegeconnect.service;

import com.collegeconnect.dto.PasswordResetRequest;
import com.collegeconnect.entity.StudentPasswordResetToken;
import com.collegeconnect.entity.StudentProfile;
import com.collegeconnect.entity.UserAccount;
import com.collegeconnect.repository.StudentPasswordResetTokenRepository;
import com.collegeconnect.repository.StudentProfileRepository;
import com.collegeconnect.repository.UserAccountRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class StudentPasswordResetService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final long RESET_TOKEN_LIFETIME_SECONDS = 30 * 60;

    private final UserAccountRepository accountRepository;
    private final StudentProfileRepository studentRepository;
    private final StudentPasswordResetTokenRepository tokenRepository;
    private final CredentialEmailOutboxService outboxService;
    private final CredentialEncryptionService encryptionService;
    private final BCryptPasswordEncoder passwordEncoder;

    public StudentPasswordResetService(
            UserAccountRepository accountRepository,
            StudentProfileRepository studentRepository,
            StudentPasswordResetTokenRepository tokenRepository,
            CredentialEmailOutboxService outboxService,
            CredentialEncryptionService encryptionService,
            BCryptPasswordEncoder passwordEncoder) {
        this.accountRepository = accountRepository;
        this.studentRepository = studentRepository;
        this.tokenRepository = tokenRepository;
        this.outboxService = outboxService;
        this.encryptionService = encryptionService;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public void request(String loginIdentifier) {
        if (!encryptionService.isConfigured()) {
            return;
        }
        UserAccount account = accountRepository.findByLoginIdentifierIgnoreCaseForUpdate(loginIdentifier.trim())
                .orElse(null);
        if (account == null
                || !"STUDENT".equalsIgnoreCase(account.getRole())
                || !"ACTIVE".equalsIgnoreCase(account.getStatus())) {
            return;
        }
        StudentProfile student = studentRepository.findByAccount_Id(account.getId()).orElse(null);
        if (student == null || student.getCollegeEmail() == null || student.getCollegeEmail().isBlank()) {
            return;
        }

        Instant now = Instant.now();
        if (!tokenRepository.findByAccount_IdAndUsedAtIsNullAndExpiresAtAfter(account.getId(), now).isEmpty()) {
            return;
        }

        String resetToken = generateToken();
        tokenRepository.save(new StudentPasswordResetToken(
                account,
                hashToken(resetToken),
                account.getCredentialVersion(),
                now.plusSeconds(RESET_TOKEN_LIFETIME_SECONDS),
                now));
        outboxService.queuePasswordReset(student, resetToken);
    }

    @Transactional
    public void complete(PasswordResetRequest request) {
        Instant now = Instant.now();
        StudentPasswordResetToken resetToken = tokenRepository.findByTokenHashForUpdate(hashToken(request.token()))
                .orElseThrow(this::invalidResetToken);
        UserAccount account = accountRepository.findByIdForUpdate(resetToken.getAccount().getId())
                .orElseThrow(this::invalidResetToken);
        if (!"STUDENT".equalsIgnoreCase(account.getRole())
                || !"ACTIVE".equalsIgnoreCase(account.getStatus())
                || resetToken.getUsedAt() != null
                || !resetToken.getExpiresAt().isAfter(now)
                || resetToken.getCredentialVersion() != account.getCredentialVersion()) {
            throw invalidResetToken();
        }
        if (!Objects.equals(request.newPassword(), request.confirmation())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password confirmation does not match");
        }
        if (!PasswordPolicy.isStrong(request.newPassword())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Password must include uppercase and lowercase letters, a number, and a symbol");
        }
        if (passwordEncoder.matches(request.newPassword(), account.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a password you have not used before");
        }

        resetToken.markUsed(now);
        account.completePasswordChange(passwordEncoder.encode(request.newPassword()));
        studentRepository.findByAccount_Id(account.getId())
                .ifPresent(student -> outboxService.cancelPending(student.getId()));
        tokenRepository.findByAccount_IdAndUsedAtIsNullAndExpiresAtAfter(account.getId(), now)
                .forEach(token -> token.markUsed(now));
    }

    private String generateToken() {
        byte[] random = new byte[32];
        SECURE_RANDOM.nextBytes(random);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(random);
    }

    private String hashToken(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.US_ASCII));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    private ResponseStatusException invalidResetToken() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password reset link is invalid or expired");
    }
}

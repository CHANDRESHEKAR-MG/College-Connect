package com.collegeconnect.notification;

import com.collegeconnect.service.CredentialEmailClaim;
import com.collegeconnect.service.CredentialEmailOutboxService;
import com.collegeconnect.service.CredentialEncryptionService;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class CredentialEmailWorker {

    private static final Logger LOGGER = LoggerFactory.getLogger(CredentialEmailWorker.class);
    private final CredentialEmailOutboxService outboxService;
    private final CredentialEncryptionService encryptionService;
    private final JavaMailSender mailSender;
    private final boolean enabled;
    private final String senderAddress;
    private final String frontendUrl;

    public CredentialEmailWorker(
            CredentialEmailOutboxService outboxService,
            CredentialEncryptionService encryptionService,
            JavaMailSender mailSender,
            @Value("${collegeconnect.onboarding.email.enabled:false}") boolean enabled,
            @Value("${collegeconnect.onboarding.email.from:}") String senderAddress,
            @Value("${collegeconnect.onboarding.frontend-url:http://localhost:5173}") String frontendUrl) {
        this.outboxService = outboxService;
        this.encryptionService = encryptionService;
        this.mailSender = mailSender;
        this.enabled = enabled;
        this.senderAddress = senderAddress;
        this.frontendUrl = frontendUrl;
    }

    @Scheduled(
            fixedDelayString = "${collegeconnect.onboarding.email.worker-delay-ms:10000}",
            initialDelayString = "${collegeconnect.onboarding.email.worker-delay-ms:10000}")
    public void processNext() {
        if (!enabled || !encryptionService.isConfigured()) {
            return;
        }
        Optional<CredentialEmailClaim> next = outboxService.claimNext();
        if (next.isEmpty()) {
            return;
        }

        CredentialEmailClaim claim = next.get();
        try {
            send(claim);
            outboxService.markSent(claim.eventId());
        } catch (MailException exception) {
            LOGGER.warn("Credential email attempt {} failed for event {}", claim.attemptNumber(), claim.eventId());
            outboxService.markFailed(claim.eventId());
        } catch (IllegalStateException exception) {
            LOGGER.error("Credential email payload could not be processed for event {}", claim.eventId());
            outboxService.markPermanentlyFailed(claim.eventId());
        }
    }

    private void send(CredentialEmailClaim claim) {
        String secret = encryptionService.decrypt(claim.encryptedPassword());
        SimpleMailMessage message = new SimpleMailMessage();
        if (senderAddress != null && !senderAddress.isBlank()) {
            message.setFrom(senderAddress);
        }
        message.setTo(claim.recipient());
        if ("ONBOARDING".equals(claim.emailType())) {
            message.setSubject("Your CollegeConnect Student Account \u2013 Login Credentials");
            message.setText("""
                    Dear %s,

                    Welcome to CollegeConnect!

                    Your student account has been successfully created by your college administrator.

                    Here are your login credentials:

                    USN / Username: %s
                    Temporary Password: %s
                    Login URL: %s

                    IMPORTANT SECURITY NOTICE:
                    This is a temporary password provided only for your first login.
                    Please log in to CollegeConnect and immediately change your password to a new, secure password.
                    Do not share your login credentials with anyone.

                    Through CollegeConnect, you can access:
                    - Your attendance records.
                    - Subject-wise attendance percentage.
                    - CIE examination marks.
                    - SEE examination marks when published.
                    - Academic performance information.
                    - College notifications and updates.

                    Best regards,
                    CollegeConnect Administration
                    """.formatted(claim.studentName(), claim.usn(), secret, frontendUrl));
        } else if ("PASSWORD_RESET".equals(claim.emailType())) {
            message.setSubject("Reset your CollegeConnect password");
            message.setText("""
                    Dear %s,

                    We received a request to reset the password for your CollegeConnect student account.
                    Use the following secure, single-use link within 30 minutes:

                    %s/?resetToken=%s

                    If you did not request this change, you can ignore this email. Your password will not change.

                    Best regards,
                    CollegeConnect Administration
                    """.formatted(claim.studentName(), frontendUrl.replaceAll("/+$", ""), secret));
        } else {
            throw new IllegalStateException("Unsupported credential email type");
        }
        mailSender.send(message);
    }
}

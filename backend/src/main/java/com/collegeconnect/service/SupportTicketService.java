package com.collegeconnect.service;

import com.collegeconnect.dto.SupportTicketRequest;
import com.collegeconnect.dto.SupportTicketResponse;
import java.util.Locale;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SupportTicketService {

    private static final Logger LOGGER = LoggerFactory.getLogger(SupportTicketService.class);

    private final JavaMailSender mailSender;
    private final String supportInbox;
    private final String senderAddress;

    public SupportTicketService(
            JavaMailSender mailSender,
            @Value("${collegeconnect.support.inbox}") String supportInbox,
            @Value("${spring.mail.username:}") String senderAddress) {
        this.mailSender = mailSender;
        this.supportInbox = supportInbox;
        this.senderAddress = senderAddress;
    }

    public SupportTicketResponse submit(SupportTicketRequest request) {
        if (request.preferredContact() != SupportTicketRequest.ContactMethod.EMAIL
                && (request.phone() == null || request.phone().isBlank())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A phone number is required for SMS or WhatsApp follow-up.");
        }

        String ticketReference = "CC-" + UUID.randomUUID()
                .toString()
                .substring(0, 8)
                .toUpperCase(Locale.ROOT);
        SimpleMailMessage message = createMessage(request, ticketReference);

        try {
            mailSender.send(message);
        } catch (MailException exception) {
            LOGGER.error("Email delivery failed for support ticket {}", ticketReference, exception);
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Ticket email delivery is temporarily unavailable.",
                    exception);
        }

        return new SupportTicketResponse(
                ticketReference,
                "Your support request has been sent to CollegeConnect Support.");
    }

    private SimpleMailMessage createMessage(SupportTicketRequest request, String ticketReference) {
        SimpleMailMessage message = new SimpleMailMessage();
        if (senderAddress != null && !senderAddress.isBlank()) {
            message.setFrom(senderAddress);
        }
        message.setTo(supportInbox);
        message.setReplyTo(request.email());
        message.setSubject("[CollegeConnect Support] " + ticketReference + " - "
                + request.subject().replaceAll("[\\r\\n]+", " ").trim());
        message.setText("""
                Ticket reference: %s
                Name: %s
                Email: %s
                Phone: %s
                Preferred reply channel: %s
                Category: %s
                Impact: %s
                Location in app: %s
                When it happened: %s
                Subject: %s

                What happened:
                %s

                Expected result:
                %s
                """.formatted(
                ticketReference,
                request.name(),
                request.email(),
                request.phone() == null || request.phone().isBlank() ? "Not provided" : request.phone(),
                request.preferredContact(),
                request.category(),
                request.impact(),
                request.location(),
                request.whenOccurred() == null || request.whenOccurred().isBlank()
                        ? "Not provided"
                        : request.whenOccurred(),
                request.subject(),
                request.whatHappened(),
                request.expectedResult()));
        return message;
    }
}

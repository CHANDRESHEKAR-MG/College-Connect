package com.collegeconnect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.doThrow;

import com.collegeconnect.dto.SupportTicketRequest;
import com.collegeconnect.dto.SupportTicketResponse;
import com.collegeconnect.service.SupportTicketService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.web.server.ResponseStatusException;

class SupportTicketServiceTest {

    @Test
    void sendsTicketToConfiguredInboxAndReturnsReference() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        SupportTicketService service =
                new SupportTicketService(mailSender, "support@example.com", "noreply@example.com");

        SupportTicketResponse response = service.submit(request(SupportTicketRequest.ContactMethod.EMAIL));

        assertThat(response.ticketReference()).startsWith("CC-");
        assertThat(response.message()).contains("sent");
        org.mockito.ArgumentCaptor<SimpleMailMessage> messageCaptor =
                org.mockito.ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(messageCaptor.capture());
        SimpleMailMessage message = messageCaptor.getValue();
        assertThat(message.getTo()).containsExactly("support@example.com");
        assertThat(message.getFrom()).isEqualTo("noreply@example.com");
        assertThat(message.getReplyTo()).isEqualTo("student@example.edu");
        assertThat(message.getSubject()).contains(response.ticketReference(), "Login fails");
        assertThat(message.getText()).contains("What happened:", "Expected result:", "EMAIL");
    }

    @Test
    void reportsDeliveryFailureInsteadOfReturningSuccess() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        doThrow(new MailSendException("SMTP unavailable"))
                .when(mailSender)
                .send(any(SimpleMailMessage.class));
        SupportTicketService service =
                new SupportTicketService(mailSender, "support@example.com", "");

        assertThatThrownBy(() -> service.submit(request(SupportTicketRequest.ContactMethod.EMAIL)))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> assertThat(((ResponseStatusException) exception).getStatusCode())
                        .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
    }

    @Test
    void requiresPhoneNumberForSmsOrWhatsappReplyPreference() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        SupportTicketService service =
                new SupportTicketService(mailSender, "support@example.com", "");
        SupportTicketRequest request = new SupportTicketRequest(
                "Test User",
                "student@example.edu",
                " ",
                SupportTicketRequest.Category.ACCOUNT_ACCESS,
                "Sign-in page",
                "Login fails",
                "The login page rejects my valid account.",
                "I expected to reach my dashboard.",
                "",
                SupportTicketRequest.Impact.MODERATE,
                SupportTicketRequest.ContactMethod.SMS);

        assertThatThrownBy(() -> service.submit(request))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> assertThat(((ResponseStatusException) exception).getStatusCode())
                        .isEqualTo(HttpStatus.BAD_REQUEST));
    }

    private SupportTicketRequest request(SupportTicketRequest.ContactMethod contactMethod) {
        return new SupportTicketRequest(
                "Test User",
                "student@example.edu",
                null,
                SupportTicketRequest.Category.ACCOUNT_ACCESS,
                "Sign-in page",
                "Login fails",
                "The login page rejects my valid account.",
                "I expected to reach my dashboard.",
                "Today",
                SupportTicketRequest.Impact.MODERATE,
                contactMethod);
    }
}

package com.collegeconnect;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.collegeconnect.service.SupportTicketRateLimiter;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class SupportTicketRateLimiterTest {

    @Test
    void limitsEachClientToThreeTicketSubmissionsPerWindow() {
        SupportTicketRateLimiter rateLimiter = new SupportTicketRateLimiter();
        for (int attempt = 0; attempt < 3; attempt++) {
            rateLimiter.check("127.0.0.1");
        }

        assertThatThrownBy(() -> rateLimiter.check("127.0.0.1"))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> org.assertj.core.api.Assertions
                        .assertThat(((ResponseStatusException) exception).getStatusCode())
                        .isEqualTo(HttpStatus.TOO_MANY_REQUESTS));
    }
}

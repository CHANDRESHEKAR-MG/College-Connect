package com.collegeconnect.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SupportTicketRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Email @Size(max = 254) String email,
        @Size(max = 24) String phone,
        @NotNull Category category,
        @NotBlank @Size(max = 100) String location,
        @NotBlank @Size(max = 140) String subject,
        @NotBlank @Size(min = 10, max = 4000) String whatHappened,
        @NotBlank @Size(max = 1200) String expectedResult,
        @Size(max = 80) String whenOccurred,
        @NotNull Impact impact,
        @NotNull ContactMethod preferredContact) {

    public enum Category {
        ACCOUNT_ACCESS,
        ATTENDANCE,
        MARKS,
        LEAVE,
        NOTIFICATIONS,
        TECHNICAL,
        OTHER
    }

    public enum Impact {
        LOW,
        MODERATE,
        HIGH,
        CRITICAL
    }

    public enum ContactMethod {
        EMAIL,
        SMS,
        WHATSAPP
    }
}

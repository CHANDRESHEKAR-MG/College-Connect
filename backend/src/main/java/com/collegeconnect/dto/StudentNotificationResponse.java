package com.collegeconnect.dto;

import java.time.Instant;

public record StudentNotificationResponse(
        Long id, String title, String message, Instant createdAt, Instant readAt) {
}

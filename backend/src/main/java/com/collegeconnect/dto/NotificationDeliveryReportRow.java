package com.collegeconnect.dto;

import java.time.Instant;

public record NotificationDeliveryReportRow(
        Long eventId,
        Long studentId,
        Long parentId,
        String templateName,
        String status,
        int attemptCount,
        Instant createdAt,
        Instant updatedAt,
        String providerMessageId,
        String deliveryStatus) {
}

package com.collegeconnect.dto;

import java.time.Instant;
import java.time.LocalDate;

public record WorkflowReportRow(
        Long recordId,
        String type,
        Long studentId,
        String studentName,
        String status,
        LocalDate startDate,
        LocalDate endDate,
        Instant createdAt) {
}

package com.collegeconnect.dto;

import java.math.BigDecimal;

public record AcademicPerformanceReportRow(
        String assessmentType,
        Long assessmentId,
        String assessmentName,
        Long studentId,
        String studentName,
        String subjectCode,
        String subjectName,
        String value,
        BigDecimal numericValue,
        BigDecimal maximumMarks,
        boolean published) {
}

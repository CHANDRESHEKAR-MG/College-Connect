package com.collegeconnect.dto;

import java.math.BigDecimal;

public record StudentDashboardProfileResponse(
        Long studentId,
        String fullName,
        String usn,
        String collegeEmail,
        String department,
        String programme,
        String semester,
        String section,
        BigDecimal lowAttendanceThreshold) {
}

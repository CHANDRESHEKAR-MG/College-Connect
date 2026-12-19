package com.collegeconnect.dto;

public record StudentResponse(
        Long studentId,
        Long accountId,
        String fullName,
        String usn,
        String collegeEmail,
        Long departmentId,
        String department,
        Long programmeId,
        String programme,
        Long semesterId,
        String semester,
        Long sectionId,
        String section,
        String accountStatus,
        String onboardingEmailStatus,
        boolean passwordChangeRequired) {
}

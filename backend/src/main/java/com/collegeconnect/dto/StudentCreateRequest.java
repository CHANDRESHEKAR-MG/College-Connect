package com.collegeconnect.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record StudentCreateRequest(
        @NotBlank @Size(max = 160) String fullName,
        @NotBlank @Size(max = 60) String usn,
        @NotBlank @Email @Size(max = 254) String collegeEmail,
        @NotNull @Positive Long departmentId,
        @NotNull @Positive Long programmeId,
        @NotNull @Positive Long semesterId,
        @NotNull @Positive Long sectionId) {
}

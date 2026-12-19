package com.collegeconnect.service;

public record CredentialEmailClaim(
        Long eventId,
        String recipient,
        String studentName,
        String usn,
        String emailType,
        String encryptedPassword,
        int attemptNumber) {
}

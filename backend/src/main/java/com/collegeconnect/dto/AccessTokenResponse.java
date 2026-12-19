package com.collegeconnect.dto;

public record AccessTokenResponse(
        String accessToken, String tokenType, long expiresInSeconds, boolean passwordChangeRequired) {

    public AccessTokenResponse(String accessToken, String tokenType, long expiresInSeconds) {
        this(accessToken, tokenType, expiresInSeconds, false);
    }
}

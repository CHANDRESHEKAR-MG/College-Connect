package com.collegeconnect.controller;

import com.collegeconnect.dto.AccessTokenResponse;
import com.collegeconnect.dto.AuthenticationErrorResponse;
import com.collegeconnect.dto.ChangePasswordRequest;
import com.collegeconnect.dto.ForgotPasswordRequest;
import com.collegeconnect.dto.ForgotPasswordResponse;
import com.collegeconnect.dto.LoginRequest;
import com.collegeconnect.dto.PasswordResetRequest;
import com.collegeconnect.service.AuthenticationService;
import com.collegeconnect.service.FirstLoginPasswordService;
import com.collegeconnect.service.StudentPasswordResetService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthenticationController {

    private final AuthenticationService authenticationService;
    private final FirstLoginPasswordService firstLoginPasswordService;
    private final StudentPasswordResetService studentPasswordResetService;

    public AuthenticationController(
            AuthenticationService authenticationService,
            FirstLoginPasswordService firstLoginPasswordService,
            StudentPasswordResetService studentPasswordResetService) {
        this.authenticationService = authenticationService;
        this.firstLoginPasswordService = firstLoginPasswordService;
        this.studentPasswordResetService = studentPasswordResetService;
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request) {
        try {
            AccessTokenResponse response = authenticationService.login(request);
            return ResponseEntity.ok(response);
        } catch (AuthenticationException exception) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new AuthenticationErrorResponse("Invalid credentials"));
        }
    }

    @PostMapping("/change-password")
    public ResponseEntity<Void> changePassword(
            @Valid @RequestBody ChangePasswordRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        Number version = jwt.getClaim("credential_version");
        firstLoginPasswordService.change(
                Long.valueOf(jwt.getSubject()),
                version == null ? 0 : version.longValue(),
                request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<ForgotPasswordResponse> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request) {
        studentPasswordResetService.request(request.loginIdentifier());
        return ResponseEntity.accepted().body(new ForgotPasswordResponse(
                "If an eligible account is registered, and email delivery is configured, reset instructions will be sent."));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<Void> resetPassword(@Valid @RequestBody PasswordResetRequest request) {
        studentPasswordResetService.complete(request);
        return ResponseEntity.noContent().build();
    }
}

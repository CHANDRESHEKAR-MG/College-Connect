package com.collegeconnect.service;

import com.collegeconnect.dto.AccessTokenResponse;
import com.collegeconnect.dto.LoginRequest;
import com.collegeconnect.security.Role;
import com.collegeconnect.security.UserAccountPrincipal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;

@Service
public class AuthenticationService {

    private static final long ACCESS_TOKEN_LIFETIME_SECONDS = 15 * 60;
    private static final String DEVELOPMENT_PARENT_LOGIN = "parent.test@collegeconnect.local";

    private final AuthenticationManager authenticationManager;
    private final JwtEncoder jwtEncoder;
    private final Environment environment;

    public AuthenticationService(
            AuthenticationManager authenticationManager,
            JwtEncoder jwtEncoder,
            Environment environment) {
        this.authenticationManager = authenticationManager;
        this.jwtEncoder = jwtEncoder;
        this.environment = environment;
    }

    public AccessTokenResponse login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(
                        request.loginIdentifier(),
                        request.password()));
        UserAccountPrincipal principal = (UserAccountPrincipal) authentication.getPrincipal();
        boolean developmentProfile = environment.acceptsProfiles(Profiles.of("dev"))
                && !environment.acceptsProfiles(Profiles.of("prod"));
        if (principal.getRole() == Role.PARENT
                && (!developmentProfile || !DEVELOPMENT_PARENT_LOGIN.equals(principal.getUsername()))) {
            throw new BadCredentialsException("Invalid credentials");
        }

        Instant issuedAt = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(principal.getId().toString())
                .claim("role", principal.getRole().name())
                .claim("password_change_required", principal.isMustChangePassword())
                .claim("credential_version", principal.getCredentialVersion())
                .id(UUID.randomUUID().toString())
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plus(ACCESS_TOKEN_LIFETIME_SECONDS, ChronoUnit.SECONDS))
                .build();

        String accessToken = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(),
                claims)).getTokenValue();
        return new AccessTokenResponse(
                accessToken,
                "Bearer",
                ACCESS_TOKEN_LIFETIME_SECONDS,
                principal.isMustChangePassword());
    }
}

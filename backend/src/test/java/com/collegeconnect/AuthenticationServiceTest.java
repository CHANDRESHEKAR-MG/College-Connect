package com.collegeconnect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.collegeconnect.dto.AccessTokenResponse;
import com.collegeconnect.dto.LoginRequest;
import com.collegeconnect.security.Role;
import com.collegeconnect.security.UserAccountPrincipal;
import com.collegeconnect.service.AuthenticationService;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

class AuthenticationServiceTest {

    private AuthenticationManager authenticationManager;
    private JwtEncoder jwtEncoder;
    private UserAccountPrincipal principal;
    private Authentication authenticatedParent;

    @BeforeEach
    void setUp() {
        authenticationManager = mock(AuthenticationManager.class);
        jwtEncoder = mock(JwtEncoder.class);
        principal = mock(UserAccountPrincipal.class);
        when(principal.getId()).thenReturn(42L);
        when(principal.getRole()).thenReturn(Role.PARENT);
        when(principal.getUsername()).thenReturn("parent.test@collegeconnect.local");
        authenticatedParent = UsernamePasswordAuthenticationToken.authenticated(
                principal,
                null,
                List.of(new SimpleGrantedAuthority("ROLE_PARENT")));
        when(authenticationManager.authenticate(any(Authentication.class))).thenReturn(authenticatedParent);

        Instant now = Instant.now();
        Jwt encodedJwt = Jwt.withTokenValue("encoded-parent-token")
                .header("alg", "HS256")
                .subject("42")
                .claim("role", Role.PARENT.name())
                .issuedAt(now)
                .expiresAt(now.plusSeconds(900))
                .build();
        when(jwtEncoder.encode(any(JwtEncoderParameters.class))).thenReturn(encodedJwt);
    }

    @Test
    void parentPasswordLoginSucceedsOnlyInDevelopmentProfile() {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("dev");

        AccessTokenResponse response = new AuthenticationService(
                authenticationManager, jwtEncoder, environment)
                .login(new LoginRequest("parent.test@collegeconnect.local", "test-password"));

        assertThat(response.accessToken()).isEqualTo("encoded-parent-token");
        assertThat(response.tokenType()).isEqualTo("Bearer");
    }

    @Test
    void parentPasswordLoginRemainsDisabledOutsideDevelopment() {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("dev", "prod");

        assertThatThrownBy(() -> new AuthenticationService(authenticationManager, jwtEncoder, environment)
                .login(new LoginRequest("parent.test@collegeconnect.local", "test-password")))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage("Invalid credentials");
    }

    @Test
    void onlyDevelopmentTestParentCanUsePasswordLoginInDevelopment() {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("dev");
        when(principal.getUsername()).thenReturn("real.parent@example.edu");

        assertThatThrownBy(() -> new AuthenticationService(authenticationManager, jwtEncoder, environment)
                .login(new LoginRequest("real.parent@example.edu", "test-password")))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage("Invalid credentials");
    }
}

package com.collegeconnect.security;

import jakarta.servlet.DispatcherType;
import com.collegeconnect.entity.UserAccount;
import com.collegeconnect.repository.UserAccountRepository;
import java.util.Collection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import java.util.Arrays;
import java.util.List;

@Configuration
public class SecurityConfiguration {

    @Value("${COLLEGECONNECT_CORS_ALLOWED_ORIGINS:http://localhost:3000,http://localhost:5173}")
    private String allowedOrigins;

    @Bean
    BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    AuthenticationManager authenticationManager(
            UserDetailsService userDetailsService,
            BCryptPasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        return new ProviderManager(provider);
    }

    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter(UserAccountRepository userAccountRepository) {
        JwtAuthenticationConverter authenticationConverter = new JwtAuthenticationConverter();
        authenticationConverter.setJwtGrantedAuthoritiesConverter(jwt -> authoritiesFor(jwt, userAccountRepository));
        return authenticationConverter;
    }

    private Collection<GrantedAuthority> authoritiesFor(
            Jwt jwt, UserAccountRepository userAccountRepository) {
        if (!jwt.hasClaim("credential_version")) {
            String legacyRole = jwt.getClaimAsString("role");
            try {
                return List.of(new SimpleGrantedAuthority("ROLE_" + Role.fromDatabaseValue(legacyRole).name()));
            } catch (IllegalArgumentException exception) {
                return List.of();
            }
        }
        Long accountId;
        try {
            accountId = Long.valueOf(jwt.getSubject());
        } catch (NumberFormatException exception) {
            return List.of();
        }
        UserAccount account = userAccountRepository.findById(accountId).orElse(null);
        if (account == null || !"ACTIVE".equalsIgnoreCase(account.getStatus())) {
            return List.of();
        }
        Number versionClaim = jwt.getClaim("credential_version");
        long tokenVersion = versionClaim == null ? 0 : versionClaim.longValue();
        if (tokenVersion != account.getCredentialVersion()) {
            return List.of();
        }
        boolean passwordChangeClaim = Boolean.TRUE.equals(jwt.getClaim("password_change_required"));
        if (account.isMustChangePassword() != passwordChangeClaim) {
            return List.of();
        }
        if (passwordChangeClaim) {
            return "STUDENT".equalsIgnoreCase(account.getRole())
                    ? List.of(new SimpleGrantedAuthority("ROLE_PASSWORD_CHANGE_REQUIRED"))
                    : List.of();
        }
        return List.of(new SimpleGrantedAuthority("ROLE_" + account.getRole()));
    }

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtAuthenticationConverter jwtAuthenticationConverter) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(
                                "/api/auth/login",
                                "/api/auth/forgot-password",
                                "/api/auth/reset-password",
                                "/actuator/health",
                                "/actuator/info").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/change-password")
                        .hasRole("PASSWORD_CHANGE_REQUIRED")
                        .requestMatchers(HttpMethod.POST, "/api/support/tickets").permitAll()
                        .requestMatchers("/api/webhooks/whatsapp").permitAll()
                        .requestMatchers("/api/admin/**").hasRole(Role.ADMIN.name())
                        .requestMatchers("/api/professor/**").hasRole(Role.PROFESSOR.name())
                        .requestMatchers("/api/student/**").hasRole(Role.STUDENT.name())
                        .requestMatchers("/api/parent/**").hasRole(Role.PARENT.name())
                        .anyRequest().denyAll())
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter)));
        return http.build();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(value -> !value.isBlank())
                .toList());
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setExposedHeaders(List.of("Content-Disposition"));
        configuration.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}

package com.collegeconnect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.collegeconnect.entity.DevAdminPasswordInitialization;
import com.collegeconnect.entity.UserAccount;
import com.collegeconnect.repository.DevAdminPasswordInitializationRepository;
import com.collegeconnect.repository.UserAccountRepository;
import com.collegeconnect.service.DevAdminPasswordInitializationService;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class DevAdminPasswordInitializationServiceTest {

    private static final String INITIAL_PASSWORD = "dev-only-test-password";

    private DevAdminPasswordInitializationRepository initializationRepository;
    private UserAccountRepository userAccountRepository;
    private BCryptPasswordEncoder passwordEncoder;
    private Environment environment;
    private DevAdminPasswordInitializationService service;
    private DevAdminPasswordInitialization initialization;
    private UserAccount account;

    @BeforeEach
    void setUp() {
        initializationRepository = mock(DevAdminPasswordInitializationRepository.class);
        userAccountRepository = mock(UserAccountRepository.class);
        passwordEncoder = new BCryptPasswordEncoder();
        environment = mock(Environment.class);
        service = new DevAdminPasswordInitializationService(
                initializationRepository, userAccountRepository, passwordEncoder, environment);
        initialization = new DevAdminPasswordInitialization(
                DevAdminPasswordInitialization.INITIALIZATION_KEY);
        account = new UserAccount(
                "admin.test@collegeconnect.local", "existing-hash", "ADMIN", "ACTIVE");
        when(initializationRepository.findByKeyForUpdate(
                        DevAdminPasswordInitialization.INITIALIZATION_KEY))
                .thenReturn(Optional.of(initialization));
        when(userAccountRepository.findByLoginIdentifierForUpdate(
                        "admin.test@collegeconnect.local"))
                .thenReturn(Optional.of(account));
    }

    @Test
    void encodesPasswordAndMarksInitializationAsCompleteOnlyOnce() {
        when(environment.getProperty("COLLEGECONNECT_ADMIN_INITIAL_PASSWORD"))
                .thenReturn(INITIAL_PASSWORD, "a-different-password-that-must-not-be-used");

        service.initializeIfNeeded();
        String encodedPassword = account.getPasswordHash();

        assertThat(encodedPassword).isNotEqualTo(INITIAL_PASSWORD);
        assertThat(passwordEncoder.matches(INITIAL_PASSWORD, encodedPassword)).isTrue();
        assertThat(initialization.isInitialized()).isTrue();

        service.initializeIfNeeded();

        assertThat(account.getPasswordHash()).isEqualTo(encodedPassword);
        assertThat(passwordEncoder.matches("a-different-password-that-must-not-be-used", encodedPassword))
                .isFalse();
        verify(userAccountRepository).save(account);
        verify(initializationRepository).save(initialization);
    }

    @Test
    void failsWhenPasswordEnvironmentVariableIsMissing() {
        when(environment.getProperty("COLLEGECONNECT_ADMIN_INITIAL_PASSWORD")).thenReturn(null);

        assertThatThrownBy(service::initializeIfNeeded)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("COLLEGECONNECT_ADMIN_INITIAL_PASSWORD");

        verify(userAccountRepository, never()).save(any());
        verify(initializationRepository, never()).save(any());
    }

    @Test
    void failsWhenTargetAdminAccountDoesNotExist() {
        when(environment.getProperty("COLLEGECONNECT_ADMIN_INITIAL_PASSWORD")).thenReturn(INITIAL_PASSWORD);
        when(userAccountRepository.findByLoginIdentifierForUpdate(
                        "admin.test@collegeconnect.local"))
                .thenReturn(Optional.empty());

        assertThatThrownBy(service::initializeIfNeeded)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("account was not found");

        verify(initializationRepository, never()).save(any());
    }

    @Test
    void failsWhenTargetAccountIsNotAnActiveAdmin() {
        when(environment.getProperty("COLLEGECONNECT_ADMIN_INITIAL_PASSWORD")).thenReturn(INITIAL_PASSWORD);
        account = new UserAccount("admin.test@collegeconnect.local", "existing-hash", "STUDENT", "ACTIVE");
        when(userAccountRepository.findByLoginIdentifierForUpdate(
                        "admin.test@collegeconnect.local"))
                .thenReturn(Optional.of(account));

        assertThatThrownBy(service::initializeIfNeeded)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("active ADMIN");

        verify(userAccountRepository, never()).save(any());
        verify(initializationRepository, never()).save(any());
    }

    @Test
    void failsWhenTargetAdminAccountIsInactive() {
        when(environment.getProperty("COLLEGECONNECT_ADMIN_INITIAL_PASSWORD")).thenReturn(INITIAL_PASSWORD);
        account = new UserAccount("admin.test@collegeconnect.local", "existing-hash", "ADMIN", "INACTIVE");
        when(userAccountRepository.findByLoginIdentifierForUpdate(
                        "admin.test@collegeconnect.local"))
                .thenReturn(Optional.of(account));

        assertThatThrownBy(service::initializeIfNeeded)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("active ADMIN");

        verify(userAccountRepository, never()).save(any());
        verify(initializationRepository, never()).save(any());
    }

    @Test
    void failsWhenPasswordDoesNotMeetMinimumLength() {
        when(environment.getProperty("COLLEGECONNECT_ADMIN_INITIAL_PASSWORD")).thenReturn("too-short");

        assertThatThrownBy(service::initializeIfNeeded)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("at least 12 characters");

        verify(userAccountRepository, never()).findByLoginIdentifierForUpdate(any());
        verify(userAccountRepository, never()).save(any());
        verify(initializationRepository, never()).save(any());
    }
}

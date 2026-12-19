package com.collegeconnect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.collegeconnect.dto.ChangePasswordRequest;
import com.collegeconnect.entity.UserAccount;
import com.collegeconnect.repository.UserAccountRepository;
import com.collegeconnect.service.FirstLoginPasswordService;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

class FirstLoginPasswordServiceTest {

    private static final String TEMPORARY_PASSWORD = "Temporary#Pass2026";
    private static final String NEW_PASSWORD = "CollegeConnect#2026Secure";

    private UserAccount account;
    private BCryptPasswordEncoder encoder;
    private FirstLoginPasswordService service;

    @BeforeEach
    void setUp() {
        UserAccountRepository repository = mock(UserAccountRepository.class);
        encoder = new BCryptPasswordEncoder();
        account = new UserAccount("1AB23CS001", encoder.encode(TEMPORARY_PASSWORD), "STUDENT", "ACTIVE");
        account.requirePasswordChange();
        when(repository.findByIdForUpdate(25L)).thenReturn(Optional.of(account));
        service = new FirstLoginPasswordService(repository, encoder);
    }

    @Test
    void changingPasswordHashesNewPasswordAndInvalidatesTemporaryCredentialVersion() {
        long originalVersion = account.getCredentialVersion();

        service.change(25L, originalVersion, new ChangePasswordRequest(NEW_PASSWORD, NEW_PASSWORD));

        assertThat(account.isMustChangePassword()).isFalse();
        assertThat(account.getCredentialVersion()).isEqualTo(originalVersion + 1);
        assertThat(encoder.matches(NEW_PASSWORD, account.getPasswordHash())).isTrue();
        assertThat(encoder.matches(TEMPORARY_PASSWORD, account.getPasswordHash())).isFalse();
    }

    @Test
    void rejectsPasswordReuseMismatchWeakPasswordAndStaleSession() {
        assertThatThrownBy(() -> service.change(25L, account.getCredentialVersion(),
                new ChangePasswordRequest(TEMPORARY_PASSWORD, TEMPORARY_PASSWORD)))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("different from your temporary password");
        assertThatThrownBy(() -> service.change(25L, account.getCredentialVersion(),
                new ChangePasswordRequest(NEW_PASSWORD, "DifferentPassword#2026")))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("does not match");
        assertThatThrownBy(() -> service.change(25L, account.getCredentialVersion(),
                new ChangePasswordRequest("weak", "weak")))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("uppercase and lowercase");
        assertThatThrownBy(() -> service.change(25L, account.getCredentialVersion() - 1,
                new ChangePasswordRequest(NEW_PASSWORD, NEW_PASSWORD)))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("no longer valid");
    }
}

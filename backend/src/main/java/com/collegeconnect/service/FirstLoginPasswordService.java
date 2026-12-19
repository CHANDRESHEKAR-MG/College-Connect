package com.collegeconnect.service;

import com.collegeconnect.dto.ChangePasswordRequest;
import com.collegeconnect.entity.UserAccount;
import com.collegeconnect.repository.UserAccountRepository;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class FirstLoginPasswordService {

    private final UserAccountRepository accountRepository;
    private final BCryptPasswordEncoder passwordEncoder;

    public FirstLoginPasswordService(
            UserAccountRepository accountRepository,
            BCryptPasswordEncoder passwordEncoder) {
        this.accountRepository = accountRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public void change(Long accountId, long credentialVersion, ChangePasswordRequest request) {
        UserAccount account = accountRepository.findByIdForUpdate(accountId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account is no longer available"));
        if (!"STUDENT".equalsIgnoreCase(account.getRole())
                || !account.isMustChangePassword()
                || account.getCredentialVersion() != credentialVersion) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This password-change session is no longer valid");
        }
        if (!Objects.equals(request.newPassword(), request.confirmation())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password confirmation does not match");
        }
        if (!PasswordPolicy.isStrong(request.newPassword())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Password must include uppercase and lowercase letters, a number, and a symbol");
        }
        if (passwordEncoder.matches(request.newPassword(), account.getPasswordHash())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Choose a new password different from your temporary password");
        }

        account.completePasswordChange(passwordEncoder.encode(request.newPassword()));
    }

}

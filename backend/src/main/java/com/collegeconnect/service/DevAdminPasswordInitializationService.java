package com.collegeconnect.service;

import com.collegeconnect.entity.DevAdminPasswordInitialization;
import com.collegeconnect.entity.UserAccount;
import com.collegeconnect.repository.DevAdminPasswordInitializationRepository;
import com.collegeconnect.repository.UserAccountRepository;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("dev & !prod")
public class DevAdminPasswordInitializationService {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(DevAdminPasswordInitializationService.class);
    private static final String PASSWORD_ENVIRONMENT_VARIABLE =
            "COLLEGECONNECT_ADMIN_INITIAL_PASSWORD";
    private static final String ADMIN_LOGIN_IDENTIFIER = "admin.test@collegeconnect.local";
    private static final int MINIMUM_PASSWORD_LENGTH = 12;

    private final DevAdminPasswordInitializationRepository initializationRepository;
    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;
    private final Environment environment;

    public DevAdminPasswordInitializationService(
            DevAdminPasswordInitializationRepository initializationRepository,
            UserAccountRepository userAccountRepository,
            PasswordEncoder passwordEncoder,
            Environment environment) {
        this.initializationRepository = initializationRepository;
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
        this.environment = environment;
    }

    @Transactional
    public void initializeIfNeeded() {
        DevAdminPasswordInitialization initialization = initializationRepository
                .findByKeyForUpdate(DevAdminPasswordInitialization.INITIALIZATION_KEY)
                .orElseThrow(() -> new IllegalStateException(
                        "Development Admin password initialization marker is missing"));
        if (initialization.isInitialized()) {
            LOGGER.info("Development Admin password initialization has already completed; leaving it unchanged");
            return;
        }

        String initialPassword = environment.getProperty(PASSWORD_ENVIRONMENT_VARIABLE);
        if (initialPassword == null || initialPassword.isBlank()) {
            throw new IllegalStateException(
                    PASSWORD_ENVIRONMENT_VARIABLE + " must be set for first-time dev profile startup");
        }
        if (initialPassword.length() < MINIMUM_PASSWORD_LENGTH) {
            throw new IllegalStateException(
                    PASSWORD_ENVIRONMENT_VARIABLE + " must contain at least "
                            + MINIMUM_PASSWORD_LENGTH + " characters");
        }

        UserAccount account = userAccountRepository.findByLoginIdentifierForUpdate(ADMIN_LOGIN_IDENTIFIER)
                .orElseThrow(() -> new IllegalStateException(
                        "Expected active development Admin account was not found"));
        if (!"ADMIN".equalsIgnoreCase(account.getRole())
                || !"ACTIVE".equalsIgnoreCase(account.getStatus())) {
            throw new IllegalStateException(
                    "Development Admin password initialization requires the target account to be an active ADMIN");
        }

        account.updatePasswordHash(passwordEncoder.encode(initialPassword));
        initialization.markInitialized(Instant.now());
        userAccountRepository.save(account);
        initializationRepository.save(initialization);
        LOGGER.info("Development Admin password initialization completed");
    }
}

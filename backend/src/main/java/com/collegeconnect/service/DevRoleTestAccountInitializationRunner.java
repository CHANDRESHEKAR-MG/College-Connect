package com.collegeconnect.service;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Component
@Profile("dev & !prod")
public class DevRoleTestAccountInitializationRunner implements ApplicationRunner {

    private final Environment environment;
    private final DevRoleTestAccountInitializationService initializationService;

    public DevRoleTestAccountInitializationRunner(
            Environment environment,
            DevRoleTestAccountInitializationService initializationService) {
        this.environment = environment;
        this.initializationService = initializationService;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        if (environment.getProperty("COLLEGECONNECT_DEV_TEST_ACCOUNTS_ENABLED", Boolean.class, false)) {
            initializationService.initializeIfNeeded();
        }
    }
}

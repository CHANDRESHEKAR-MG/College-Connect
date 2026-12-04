package com.collegeconnect.service;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("dev & !prod")
public class DevAdminPasswordInitializationRunner implements ApplicationRunner {

    private final DevAdminPasswordInitializationService initializationService;

    public DevAdminPasswordInitializationRunner(
            DevAdminPasswordInitializationService initializationService) {
        this.initializationService = initializationService;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        initializationService.initializeIfNeeded();
    }
}

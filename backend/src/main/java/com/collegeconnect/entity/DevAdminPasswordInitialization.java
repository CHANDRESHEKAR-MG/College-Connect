package com.collegeconnect.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "dev_admin_password_initialization")
public class DevAdminPasswordInitialization {

    public static final String INITIALIZATION_KEY = "ADMIN_TEST_PASSWORD";

    @Id
    @Column(name = "initialization_key", nullable = false, length = 60)
    private String initializationKey;

    @Column(name = "initialized_at")
    private Instant initializedAt;

    protected DevAdminPasswordInitialization() {
    }

    public DevAdminPasswordInitialization(String initializationKey) {
        this.initializationKey = initializationKey;
    }

    public boolean isInitialized() {
        return initializedAt != null;
    }

    public void markInitialized(Instant initializedAt) {
        this.initializedAt = initializedAt;
    }
}

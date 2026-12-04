package com.collegeconnect.repository;

import com.collegeconnect.entity.DevAdminPasswordInitialization;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DevAdminPasswordInitializationRepository
        extends JpaRepository<DevAdminPasswordInitialization, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select initialization from DevAdminPasswordInitialization initialization "
            + "where initialization.initializationKey = :key")
    Optional<DevAdminPasswordInitialization> findByKeyForUpdate(@Param("key") String key);
}

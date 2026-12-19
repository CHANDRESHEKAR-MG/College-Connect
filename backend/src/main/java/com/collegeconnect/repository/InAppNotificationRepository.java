package com.collegeconnect.repository;

import com.collegeconnect.entity.InAppNotification;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InAppNotificationRepository extends JpaRepository<InAppNotification, Long> {

    List<InAppNotification> findByRecipient_IdOrderByCreatedAtDesc(Long accountId, Pageable pageable);
}

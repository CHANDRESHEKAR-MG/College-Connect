package com.collegeconnect.service;

import com.collegeconnect.dto.NotificationDeliveryReportRow;
import com.collegeconnect.entity.NotificationAttempt;
import com.collegeconnect.entity.NotificationOutbox;
import com.collegeconnect.repository.NotificationAttemptRepository;
import com.collegeconnect.repository.NotificationOutboxRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class NotificationDeliveryReportService {

    private final NotificationOutboxRepository outboxRepository;
    private final NotificationAttemptRepository attemptRepository;

    public NotificationDeliveryReportService(
            NotificationOutboxRepository outboxRepository,
            NotificationAttemptRepository attemptRepository) {
        this.outboxRepository = outboxRepository;
        this.attemptRepository = attemptRepository;
    }

    @Transactional(readOnly = true)
    public List<NotificationDeliveryReportRow> report(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null || endDate.isBefore(startDate)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Start date must be on or before end date");
        }
        Instant start = startDate.atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant end = endDate.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        List<NotificationDeliveryReportRow> rows = new ArrayList<>();
        for (NotificationOutbox event : outboxRepository.findAll()) {
            if (event.getCreatedAt().isBefore(start) || !event.getCreatedAt().isBefore(end)) {
                continue;
            }
            String providerMessageId = null;
            String deliveryStatus = null;
            for (NotificationAttempt attempt : attemptRepository.findAll()) {
                if (attempt.getEvent().getId().equals(event.getId())) {
                    if (attempt.getProviderMessageId() != null) {
                        providerMessageId = attempt.getProviderMessageId();
                    }
                    if (attempt.getDeliveryStatus() != null) {
                        deliveryStatus = attempt.getDeliveryStatus();
                    }
                }
            }
            rows.add(new NotificationDeliveryReportRow(
                    event.getId(),
                    event.getStudent().getId(),
                    event.getParent() == null ? null : event.getParent().getId(),
                    event.getTemplateName(),
                    event.getStatus(),
                    event.getAttemptCount(),
                    event.getCreatedAt(),
                    event.getUpdatedAt(),
                    providerMessageId,
                    deliveryStatus));
        }
        if (rows.size() > 5000) {
            throw new ResponseStatusException(
                    HttpStatus.PAYLOAD_TOO_LARGE, "Notification report exceeds 5000 rows");
        }
        return rows;
    }
}

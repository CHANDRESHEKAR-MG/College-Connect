package com.collegeconnect.controller;

import com.collegeconnect.dto.AcademicPerformanceReportRow;
import com.collegeconnect.dto.NotificationDeliveryReportRow;
import com.collegeconnect.service.AcademicPerformanceReportService;
import com.collegeconnect.service.NotificationDeliveryReportService;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ReportingController {

    private final AcademicPerformanceReportService academicReportService;
    private final NotificationDeliveryReportService notificationReportService;

    public ReportingController(
            AcademicPerformanceReportService academicReportService,
            NotificationDeliveryReportService notificationReportService) {
        this.academicReportService = academicReportService;
        this.notificationReportService = notificationReportService;
    }

    @GetMapping("/api/admin/reports/academic")
    public ResponseEntity<List<AcademicPerformanceReportRow>> academicReport(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return ResponseEntity.ok(academicReportService.report(startDate, endDate));
    }

    @GetMapping("/api/admin/reports/notifications")
    public ResponseEntity<List<NotificationDeliveryReportRow>> notificationReport(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return ResponseEntity.ok(notificationReportService.report(startDate, endDate));
    }
}

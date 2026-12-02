package com.collegeconnect.controller;

import com.collegeconnect.dto.WorkflowReportRow;
import com.collegeconnect.service.WorkflowReportService;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class WorkflowReportController {

    private final WorkflowReportService reportService;

    public WorkflowReportController(WorkflowReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/api/admin/reports/workflows")
    public ResponseEntity<List<WorkflowReportRow>> adminReport(
            @RequestParam("startDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam("endDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return ResponseEntity.ok(reportService.adminReport(startDate, endDate));
    }

    @GetMapping("/api/professor/reports/workflows")
    public ResponseEntity<List<WorkflowReportRow>> professorReport(
            @RequestParam("startDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam("endDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            Authentication authentication) {
        return ResponseEntity.ok(reportService.professorReport(
                Long.valueOf(authentication.getName()), startDate, endDate));
    }
}

package com.collegeconnect.controller;

import com.collegeconnect.dto.StudentDashboardProfileResponse;
import com.collegeconnect.dto.StudentNotificationResponse;
import com.collegeconnect.repository.InAppNotificationRepository;
import com.collegeconnect.service.StudentManagementService;
import java.util.List;
import java.math.BigDecimal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class StudentDashboardController {

    private final StudentManagementService studentManagementService;
    private final InAppNotificationRepository notificationRepository;
    private final BigDecimal lowAttendanceThreshold;

    public StudentDashboardController(
            StudentManagementService studentManagementService,
            InAppNotificationRepository notificationRepository,
            @Value("${collegeconnect.attendance.low-attendance-threshold:75}") BigDecimal lowAttendanceThreshold) {
        this.studentManagementService = studentManagementService;
        this.notificationRepository = notificationRepository;
        this.lowAttendanceThreshold = lowAttendanceThreshold;
    }

    @GetMapping("/api/student/dashboard/profile")
    public ResponseEntity<StudentDashboardProfileResponse> profile(Authentication authentication) {
        return ResponseEntity.ok(studentManagementService.ownDashboardProfile(
                currentAccountId(authentication), lowAttendanceThreshold));
    }

    @GetMapping("/api/student/notifications")
    public ResponseEntity<List<StudentNotificationResponse>> notifications(Authentication authentication) {
        return ResponseEntity.ok(notificationRepository
                .findByRecipient_IdOrderByCreatedAtDesc(currentAccountId(authentication), PageRequest.of(0, 30))
                .stream()
                .map(item -> new StudentNotificationResponse(
                        item.getId(), item.getTitle(), item.getMessage(), item.getCreatedAt(), item.getReadAt()))
                .toList());
    }

    private Long currentAccountId(Authentication authentication) {
        return Long.valueOf(authentication.getName());
    }
}

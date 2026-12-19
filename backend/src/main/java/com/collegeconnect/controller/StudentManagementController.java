package com.collegeconnect.controller;

import com.collegeconnect.dto.StudentCreateRequest;
import com.collegeconnect.dto.StudentOptionsResponse;
import com.collegeconnect.dto.StudentResponse;
import com.collegeconnect.service.StudentManagementService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/students")
public class StudentManagementController {

    private final StudentManagementService studentManagementService;

    public StudentManagementController(StudentManagementService studentManagementService) {
        this.studentManagementService = studentManagementService;
    }

    @GetMapping
    public ResponseEntity<List<StudentResponse>> list(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) Long semesterId,
            @RequestParam(required = false) Long sectionId) {
        return ResponseEntity.ok(studentManagementService.list(query, departmentId, semesterId, sectionId));
    }

    @GetMapping("/options")
    public ResponseEntity<StudentOptionsResponse> options() {
        return ResponseEntity.ok(studentManagementService.options());
    }

    @PostMapping
    public ResponseEntity<StudentResponse> create(
            @Valid @RequestBody StudentCreateRequest request, Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                studentManagementService.create(request, currentAccountId(authentication)));
    }

    @GetMapping("/{studentId}")
    public ResponseEntity<StudentResponse> get(@PathVariable Long studentId) {
        return ResponseEntity.ok(studentManagementService.get(studentId));
    }

    @PostMapping("/{studentId}/resend-onboarding")
    public ResponseEntity<StudentResponse> resendOnboarding(
            @PathVariable Long studentId, Authentication authentication) {
        return ResponseEntity.ok(studentManagementService.resetPassword(studentId, currentAccountId(authentication)));
    }

    @PostMapping("/{studentId}/reset-password")
    public ResponseEntity<StudentResponse> resetPassword(
            @PathVariable Long studentId, Authentication authentication) {
        return ResponseEntity.ok(studentManagementService.resetPassword(studentId, currentAccountId(authentication)));
    }

    private Long currentAccountId(Authentication authentication) {
        return Long.valueOf(authentication.getName());
    }
}

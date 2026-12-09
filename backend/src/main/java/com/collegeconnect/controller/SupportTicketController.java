package com.collegeconnect.controller;

import com.collegeconnect.dto.SupportTicketRequest;
import com.collegeconnect.dto.SupportTicketResponse;
import com.collegeconnect.service.SupportTicketRateLimiter;
import com.collegeconnect.service.SupportTicketService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SupportTicketController {

    private final SupportTicketService supportTicketService;
    private final SupportTicketRateLimiter rateLimiter;

    public SupportTicketController(
            SupportTicketService supportTicketService,
            SupportTicketRateLimiter rateLimiter) {
        this.supportTicketService = supportTicketService;
        this.rateLimiter = rateLimiter;
    }

    @PostMapping("/api/support/tickets")
    public ResponseEntity<SupportTicketResponse> create(
            @Valid @RequestBody SupportTicketRequest request,
            HttpServletRequest servletRequest) {
        rateLimiter.check(servletRequest.getRemoteAddr());
        return ResponseEntity.status(HttpStatus.CREATED).body(supportTicketService.submit(request));
    }
}

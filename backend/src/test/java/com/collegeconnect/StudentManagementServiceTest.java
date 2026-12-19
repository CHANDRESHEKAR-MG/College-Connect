package com.collegeconnect;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.collegeconnect.dto.StudentCreateRequest;
import com.collegeconnect.repository.DepartmentRepository;
import com.collegeconnect.repository.AuditLogRepository;
import com.collegeconnect.repository.ProgrammeRepository;
import com.collegeconnect.repository.SectionRepository;
import com.collegeconnect.repository.SemesterRepository;
import com.collegeconnect.repository.StudentProfileRepository;
import com.collegeconnect.repository.UserAccountRepository;
import com.collegeconnect.service.CredentialEmailOutboxService;
import com.collegeconnect.service.StudentManagementService;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

class StudentManagementServiceTest {

    private StudentProfileRepository students;
    private UserAccountRepository accounts;
    private StudentManagementService service;

    @BeforeEach
    void setUp() {
        students = mock(StudentProfileRepository.class);
        accounts = mock(UserAccountRepository.class);
        service = new StudentManagementService(
                students,
                accounts,
                mock(DepartmentRepository.class),
                mock(ProgrammeRepository.class),
                mock(SemesterRepository.class),
                mock(SectionRepository.class),
                mock(AuditLogRepository.class),
                new BCryptPasswordEncoder(),
                mock(CredentialEmailOutboxService.class));
    }

    @Test
    void rejectsDuplicateUsnBeforeCreatingAnAccount() {
        when(students.existsByCollegeIdentifierIgnoreCase("1AB23CS001")).thenReturn(true);

        assertThatThrownBy(() -> service.create(validRequest(), 99L))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(error -> org.assertj.core.api.Assertions.assertThat(
                        ((ResponseStatusException) error).getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
        verify(accounts, never()).saveAndFlush(org.mockito.ArgumentMatchers.any());
        verify(students, never()).saveAndFlush(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void rejectsDuplicateCollegeEmailBeforeCreatingAnAccount() {
        when(accounts.findByLoginIdentifierIgnoreCase("1AB23CS001")).thenReturn(Optional.empty());
        when(students.existsByCollegeEmailIgnoreCase("student@college.edu")).thenReturn(true);

        assertThatThrownBy(() -> service.create(validRequest(), 99L))
                .isInstanceOf(ResponseStatusException.class);
        verify(accounts, never()).saveAndFlush(org.mockito.ArgumentMatchers.any());
        verify(students, never()).saveAndFlush(org.mockito.ArgumentMatchers.any());
    }

    private StudentCreateRequest validRequest() {
        return new StudentCreateRequest(
                "Test Student", "1AB23CS001", "student@college.edu", 1L, 2L, 3L, 4L);
    }
}

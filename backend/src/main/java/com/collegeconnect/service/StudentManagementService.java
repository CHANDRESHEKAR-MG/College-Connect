package com.collegeconnect.service;

import com.collegeconnect.dto.StudentCreateRequest;
import com.collegeconnect.dto.StudentDashboardProfileResponse;
import com.collegeconnect.dto.StudentOptionsResponse;
import com.collegeconnect.dto.StudentResponse;
import com.collegeconnect.entity.Department;
import com.collegeconnect.entity.AuditLog;
import com.collegeconnect.entity.Programme;
import com.collegeconnect.entity.Section;
import com.collegeconnect.entity.Semester;
import com.collegeconnect.entity.StudentProfile;
import com.collegeconnect.entity.UserAccount;
import com.collegeconnect.repository.DepartmentRepository;
import com.collegeconnect.repository.AuditLogRepository;
import com.collegeconnect.repository.ProgrammeRepository;
import com.collegeconnect.repository.SectionRepository;
import com.collegeconnect.repository.SemesterRepository;
import com.collegeconnect.repository.StudentProfileRepository;
import com.collegeconnect.repository.UserAccountRepository;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.time.Instant;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class StudentManagementService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final StudentProfileRepository studentRepository;
    private final UserAccountRepository accountRepository;
    private final DepartmentRepository departmentRepository;
    private final ProgrammeRepository programmeRepository;
    private final SemesterRepository semesterRepository;
    private final SectionRepository sectionRepository;
    private final AuditLogRepository auditLogRepository;
    private final BCryptPasswordEncoder passwordEncoder;
    private final CredentialEmailOutboxService outboxService;

    public StudentManagementService(
            StudentProfileRepository studentRepository,
            UserAccountRepository accountRepository,
            DepartmentRepository departmentRepository,
            ProgrammeRepository programmeRepository,
            SemesterRepository semesterRepository,
            SectionRepository sectionRepository,
            AuditLogRepository auditLogRepository,
            BCryptPasswordEncoder passwordEncoder,
            CredentialEmailOutboxService outboxService) {
        this.studentRepository = studentRepository;
        this.accountRepository = accountRepository;
        this.departmentRepository = departmentRepository;
        this.programmeRepository = programmeRepository;
        this.semesterRepository = semesterRepository;
        this.sectionRepository = sectionRepository;
        this.auditLogRepository = auditLogRepository;
        this.passwordEncoder = passwordEncoder;
        this.outboxService = outboxService;
    }

    @Transactional
    public StudentResponse create(StudentCreateRequest request, Long adminAccountId) {
        String usn = request.usn().trim().toUpperCase(Locale.ROOT);
        String email = request.collegeEmail().trim().toLowerCase(Locale.ROOT);
        if (studentRepository.existsByCollegeIdentifierIgnoreCase(usn)
                || accountRepository.findByLoginIdentifierIgnoreCase(usn).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A student account already exists for this USN");
        }
        if (studentRepository.existsByCollegeEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A student account already uses this email address");
        }

        Department department = departmentRepository.findById(request.departmentId())
                .orElseThrow(() -> badAcademicSelection("Department"));
        Programme programme = programmeRepository.findById(request.programmeId())
                .orElseThrow(() -> badAcademicSelection("Programme"));
        Semester semester = semesterRepository.findById(request.semesterId())
                .orElseThrow(() -> badAcademicSelection("Semester"));
        Section section = sectionRepository.findById(request.sectionId())
                .orElseThrow(() -> badAcademicSelection("Section"));
        if (!programme.getDepartment().getId().equals(department.getId())
                || !section.getProgramme().getId().equals(programme.getId())
                || !section.getSemester().getId().equals(semester.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Department, programme, semester and section must match");
        }

        String temporaryPassword = generateTemporaryPassword();
        UserAccount account = new UserAccount(usn, passwordEncoder.encode(temporaryPassword), "STUDENT", "ACTIVE");
        account.requirePasswordChange();
        accountRepository.saveAndFlush(account);

        StudentProfile student = studentRepository.saveAndFlush(new StudentProfile(
                account,
                usn,
                email,
                programme,
                section,
                request.fullName().trim(),
                "ACTIVE"));
        outboxService.queue(student, temporaryPassword);
        auditLogRepository.save(new AuditLog(
                requireAdmin(adminAccountId),
                "ADMIN",
                "STUDENT_ACCOUNT_CREATED",
                "STUDENT_PROFILE",
                student.getId().toString(),
                null,
                Instant.now()));
        return toResponse(student);
    }

    @Transactional(readOnly = true)
    public List<StudentResponse> list(
            String query, Long departmentId, Long semesterId, Long sectionId) {
        String search = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        return studentRepository.findAll(Sort.by(Sort.Direction.ASC, "collegeIdentifier")).stream()
                .filter(student -> search.isBlank()
                        || student.getDisplayName().toLowerCase(Locale.ROOT).contains(search)
                        || student.getCollegeIdentifier().toLowerCase(Locale.ROOT).contains(search))
                .filter(student -> departmentId == null
                        || student.getProgramme().getDepartment().getId().equals(departmentId))
                .filter(student -> semesterId == null
                        || student.getSection().getSemester().getId().equals(semesterId))
                .filter(student -> sectionId == null || student.getSection().getId().equals(sectionId))
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public StudentResponse get(Long studentId) {
        return toResponse(requireStudent(studentId));
    }

    @Transactional
    public StudentResponse resetPassword(Long studentId, Long adminAccountId) {
        StudentProfile student = requireStudent(studentId);
        outboxService.cancelPending(studentId);
        String temporaryPassword = generateTemporaryPassword();
        UserAccount account = student.getAccount();
        account.updatePasswordHash(passwordEncoder.encode(temporaryPassword));
        account.requirePasswordChange();
        outboxService.queue(student, temporaryPassword);
        auditLogRepository.save(new AuditLog(
                requireAdmin(adminAccountId),
                "ADMIN",
                "STUDENT_PASSWORD_RESET",
                "STUDENT_PROFILE",
                studentId.toString(),
                null,
                Instant.now()));
        return toResponse(student);
    }

    @Transactional(readOnly = true)
    public StudentOptionsResponse options() {
        return new StudentOptionsResponse(
                departmentRepository.findAll(Sort.by("name")).stream()
                        .map(department -> new StudentOptionsResponse.DepartmentOption(
                                department.getId(), department.getName()))
                        .toList(),
                programmeRepository.findAll(Sort.by("name")).stream()
                        .map(programme -> new StudentOptionsResponse.ProgrammeOption(
                                programme.getId(), programme.getDepartment().getId(), programme.getName()))
                        .toList(),
                semesterRepository.findAll(Sort.by("name")).stream()
                        .map(semester -> new StudentOptionsResponse.SemesterOption(
                                semester.getId(), semester.getName(), semester.getAcademicYear().getName()))
                        .toList(),
                sectionRepository.findAll(Sort.by("name")).stream()
                        .map(section -> new StudentOptionsResponse.SectionOption(
                                section.getId(),
                                section.getProgramme().getId(),
                                section.getSemester().getId(),
                                section.getName()))
                        .toList());
    }

    @Transactional(readOnly = true)
    public StudentDashboardProfileResponse ownDashboardProfile(Long accountId, java.math.BigDecimal lowAttendanceThreshold) {
        StudentProfile student = studentRepository.findByAccount_Id(accountId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student profile not found"));
        return new StudentDashboardProfileResponse(
                student.getId(),
                student.getDisplayName(),
                student.getCollegeIdentifier(),
                student.getCollegeEmail(),
                student.getProgramme().getDepartment().getName(),
                student.getProgramme().getName(),
                student.getSection().getSemester().getName(),
                student.getSection().getName(),
                lowAttendanceThreshold);
    }

    private StudentProfile requireStudent(Long studentId) {
        return studentRepository.findById(studentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found"));
    }

    private UserAccount requireAdmin(Long adminAccountId) {
        return accountRepository.findById(adminAccountId)
                .filter(account -> "ADMIN".equalsIgnoreCase(account.getRole()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Admin account not found"));
    }

    private StudentResponse toResponse(StudentProfile student) {
        return new StudentResponse(
                student.getId(),
                student.getAccount().getId(),
                student.getDisplayName(),
                student.getCollegeIdentifier(),
                student.getCollegeEmail(),
                student.getProgramme().getDepartment().getId(),
                student.getProgramme().getDepartment().getName(),
                student.getProgramme().getId(),
                student.getProgramme().getName(),
                student.getSection().getSemester().getId(),
                student.getSection().getSemester().getName(),
                student.getSection().getId(),
                student.getSection().getName(),
                student.getAccount().getStatus(),
                student.getOnboardingEmailStatus(),
                student.getAccount().isMustChangePassword());
    }

    private String generateTemporaryPassword() {
        byte[] random = new byte[32];
        SECURE_RANDOM.nextBytes(random);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(random);
    }

    private ResponseStatusException badAcademicSelection(String type) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, type + " selection is invalid");
    }
}

package com.collegeconnect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.collegeconnect.dto.AccessTokenResponse;
import com.collegeconnect.dto.LoginRequest;
import com.collegeconnect.dto.StudentCreateRequest;
import com.collegeconnect.entity.AcademicYear;
import com.collegeconnect.entity.Department;
import com.collegeconnect.entity.Programme;
import com.collegeconnect.entity.Section;
import com.collegeconnect.entity.Semester;
import com.collegeconnect.entity.StudentProfile;
import com.collegeconnect.entity.UserAccount;
import com.collegeconnect.repository.AcademicYearRepository;
import com.collegeconnect.repository.DepartmentRepository;
import com.collegeconnect.repository.ProgrammeRepository;
import com.collegeconnect.repository.SectionRepository;
import com.collegeconnect.repository.SemesterRepository;
import com.collegeconnect.repository.StudentProfileRepository;
import com.collegeconnect.repository.UserAccountRepository;
import com.collegeconnect.service.CredentialEncryptionService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.http.MediaType;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StudentOnboardingIntegrationTest extends IntegrationTestSupport {

    private static final String ADMIN_PASSWORD = "Admin#Password2026";
    private static final String NEW_STUDENT_PASSWORD = "CollegeConnect#2026Secure";
    private static final String EMAIL_ENCRYPTION_KEY = generateKey();

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private UserAccountRepository accountRepository;
    @Autowired private StudentProfileRepository studentRepository;
    @Autowired private DepartmentRepository departmentRepository;
    @Autowired private ProgrammeRepository programmeRepository;
    @Autowired private AcademicYearRepository academicYearRepository;
    @Autowired private SemesterRepository semesterRepository;
    @Autowired private SectionRepository sectionRepository;
    @Autowired private CredentialEncryptionService encryptionService;
    @Autowired private JdbcTemplate jdbcTemplate;

    private String adminToken;
    private StudentCreateRequest validStudentRequest;

    @DynamicPropertySource
    static void registerCredentialEncryptionKey(DynamicPropertyRegistry registry) {
        registry.add("collegeconnect.onboarding.encryption-key", () -> EMAIL_ENCRYPTION_KEY);
    }

    @BeforeEach
    void setUp() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        UserAccount admin = accountRepository.saveAndFlush(new UserAccount(
                "onboarding-admin-" + suffix,
                passwordEncoder.encode(ADMIN_PASSWORD),
                "ADMIN",
                "ACTIVE"));

        Department department = departmentRepository.saveAndFlush(new Department("Onboarding " + suffix));
        Programme programme = programmeRepository.saveAndFlush(new Programme(department, "B.E. Computer Science"));
        AcademicYear year = academicYearRepository.saveAndFlush(new AcademicYear(
                "AY-" + suffix, LocalDate.of(2026, 6, 1), LocalDate.of(2027, 5, 31)));
        Semester semester = semesterRepository.saveAndFlush(new Semester(
                year, "Semester 1", LocalDate.of(2026, 6, 1), LocalDate.of(2026, 12, 31)));
        Section section = sectionRepository.saveAndFlush(new Section(programme, semester, "A"));
        validStudentRequest = new StudentCreateRequest(
                "New Student",
                "1AB23CS" + suffix.substring(0, 3).toUpperCase(),
                "student-" + suffix + "@college.edu",
                department.getId(),
                programme.getId(),
                semester.getId(),
                section.getId());

        AccessTokenResponse adminLogin = login(admin.getLoginIdentifier(), ADMIN_PASSWORD);
        adminToken = adminLogin.accessToken();
    }

    @Test
    void adminOnboardsStudentAndStudentMustChangePasswordBeforeAccess() throws Exception {
        MvcResult createdResult = mockMvc.perform(post("/api/admin/students")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validStudentRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.usn").value(validStudentRequest.usn()))
                .andExpect(jsonPath("$.accountStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.onboardingEmailStatus").value("PENDING"))
                .andExpect(jsonPath("$.passwordChangeRequired").value(true))
                .andExpect(jsonPath("$.temporaryPassword").doesNotExist())
                .andReturn();

        long studentId = objectMapper.readTree(createdResult.getResponse().getContentAsString())
                .get("studentId").asLong();
        StudentProfile student = studentRepository.findById(studentId).orElseThrow();
        UserAccount studentAccount = accountRepository.findById(student.getAccount().getId()).orElseThrow();
        assertThat(studentAccount.getLoginIdentifier()).isEqualTo(validStudentRequest.usn());
        assertThat(studentAccount.getRole()).isEqualTo("STUDENT");
        assertThat(student.getCollegeEmail()).isEqualTo(validStudentRequest.collegeEmail());

        String encryptedPayload = jdbcTemplate.queryForObject(
                "select encrypted_payload from credential_email_outbox where student_id = ?",
                String.class,
                studentId);
        String temporaryPassword = encryptionService.decrypt(encryptedPayload);
        assertThat(encryptedPayload).doesNotContain(temporaryPassword);
        assertThat(passwordEncoder.matches(temporaryPassword, studentAccount.getPasswordHash())).isTrue();

        AccessTokenResponse temporaryLogin = login(validStudentRequest.usn(), temporaryPassword);
        assertThat(temporaryLogin.passwordChangeRequired()).isTrue();
        mockMvc.perform(get("/api/student/me")
                        .header("Authorization", "Bearer " + temporaryLogin.accessToken()))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/auth/change-password")
                        .header("Authorization", "Bearer " + temporaryLogin.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new PasswordChange(NEW_STUDENT_PASSWORD, NEW_STUDENT_PASSWORD))))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/student/me")
                        .header("Authorization", "Bearer " + temporaryLogin.accessToken()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(
                                validStudentRequest.usn(), temporaryPassword))))
                .andExpect(status().isUnauthorized());

        AccessTokenResponse freshLogin = login(validStudentRequest.usn(), NEW_STUDENT_PASSWORD);
        assertThat(freshLogin.passwordChangeRequired()).isFalse();
        mockMvc.perform(get("/api/student/me")
                        .header("Authorization", "Bearer " + freshLogin.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.collegeIdentifier").value(validStudentRequest.usn()));
    }

    @Test
    void rejectsDuplicateUsnEmailAndInvalidAcademicSelections() throws Exception {
        mockMvc.perform(post("/api/admin/students")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validStudentRequest)))
                .andExpect(status().isCreated());

        StudentCreateRequest duplicateUsn = new StudentCreateRequest(
                "Another Student",
                validStudentRequest.usn().toLowerCase(),
                "another-" + UUID.randomUUID() + "@college.edu",
                validStudentRequest.departmentId(),
                validStudentRequest.programmeId(),
                validStudentRequest.semesterId(),
                validStudentRequest.sectionId());
        mockMvc.perform(post("/api/admin/students")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicateUsn)))
                .andExpect(status().isConflict());

        StudentCreateRequest duplicateEmail = new StudentCreateRequest(
                "Another Student",
                "2CD23CS" + UUID.randomUUID().toString().substring(0, 3).toUpperCase(),
                validStudentRequest.collegeEmail(),
                validStudentRequest.departmentId(),
                validStudentRequest.programmeId(),
                validStudentRequest.semesterId(),
                validStudentRequest.sectionId());
        mockMvc.perform(post("/api/admin/students")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicateEmail)))
                .andExpect(status().isConflict());

        StudentCreateRequest invalidAcademicPlacement = new StudentCreateRequest(
                "Invalid Student",
                "3EF23CS" + UUID.randomUUID().toString().substring(0, 3).toUpperCase(),
                "invalid-" + UUID.randomUUID() + "@college.edu",
                validStudentRequest.departmentId(),
                validStudentRequest.programmeId(),
                validStudentRequest.semesterId() + 100_000,
                validStudentRequest.sectionId());
        mockMvc.perform(post("/api/admin/students")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidAcademicPlacement)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/admin/students")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("query", validStudentRequest.usn()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].temporaryPassword").doesNotExist());
    }

    private AccessTokenResponse login(String identifier, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(identifier, password))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readValue(result.getResponse().getContentAsString(), AccessTokenResponse.class);
    }

    private static String generateKey() {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        return Base64.getEncoder().encodeToString(key);
    }

    private record PasswordChange(String newPassword, String confirmation) {}
}

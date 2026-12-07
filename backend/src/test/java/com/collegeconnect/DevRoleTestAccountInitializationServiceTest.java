package com.collegeconnect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.collegeconnect.entity.AcademicYear;
import com.collegeconnect.entity.Department;
import com.collegeconnect.entity.ParentProfile;
import com.collegeconnect.entity.ProfessorProfile;
import com.collegeconnect.entity.Programme;
import com.collegeconnect.entity.Section;
import com.collegeconnect.entity.Semester;
import com.collegeconnect.entity.StudentProfile;
import com.collegeconnect.entity.UserAccount;
import com.collegeconnect.repository.AcademicYearRepository;
import com.collegeconnect.repository.DepartmentRepository;
import com.collegeconnect.repository.ParentProfileRepository;
import com.collegeconnect.repository.ProfessorProfileRepository;
import com.collegeconnect.repository.ProgrammeRepository;
import com.collegeconnect.repository.SectionRepository;
import com.collegeconnect.repository.SemesterRepository;
import com.collegeconnect.repository.StudentProfileRepository;
import com.collegeconnect.repository.UserAccountRepository;
import com.collegeconnect.service.DevRoleTestAccountInitializationService;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class DevRoleTestAccountInitializationServiceTest {

    private static final String PROFESSOR_PASSWORD = "dev-professor-password";
    private static final String STUDENT_PASSWORD = "dev-student-password";
    private static final String PARENT_PASSWORD = "dev-parent-password";

    private UserAccountRepository userAccountRepository;
    private ProfessorProfileRepository professorProfileRepository;
    private StudentProfileRepository studentProfileRepository;
    private ParentProfileRepository parentProfileRepository;
    private DepartmentRepository departmentRepository;
    private ProgrammeRepository programmeRepository;
    private AcademicYearRepository academicYearRepository;
    private SemesterRepository semesterRepository;
    private SectionRepository sectionRepository;
    private BCryptPasswordEncoder passwordEncoder;
    private DevRoleTestAccountInitializationService service;

    @BeforeEach
    void setUp() {
        userAccountRepository = mock(UserAccountRepository.class);
        professorProfileRepository = mock(ProfessorProfileRepository.class);
        studentProfileRepository = mock(StudentProfileRepository.class);
        parentProfileRepository = mock(ParentProfileRepository.class);
        departmentRepository = mock(DepartmentRepository.class);
        programmeRepository = mock(ProgrammeRepository.class);
        academicYearRepository = mock(AcademicYearRepository.class);
        semesterRepository = mock(SemesterRepository.class);
        sectionRepository = mock(SectionRepository.class);
        passwordEncoder = new BCryptPasswordEncoder();
        Environment environment = mock(Environment.class);

        when(environment.getProperty("COLLEGECONNECT_DEV_PROFESSOR_INITIAL_PASSWORD"))
                .thenReturn(PROFESSOR_PASSWORD);
        when(environment.getProperty("COLLEGECONNECT_DEV_STUDENT_INITIAL_PASSWORD"))
                .thenReturn(STUDENT_PASSWORD);
        when(environment.getProperty("COLLEGECONNECT_DEV_PARENT_INITIAL_PASSWORD"))
                .thenReturn(PARENT_PASSWORD);
        when(userAccountRepository.saveAndFlush(any(UserAccount.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(departmentRepository.saveAndFlush(any(Department.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(programmeRepository.saveAndFlush(any(Programme.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(academicYearRepository.saveAndFlush(any(AcademicYear.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(semesterRepository.saveAndFlush(any(Semester.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(sectionRepository.saveAndFlush(any(Section.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(professorProfileRepository.findByAccount_Id(any())).thenReturn(Optional.empty());
        when(studentProfileRepository.findByAccount_Id(any())).thenReturn(Optional.empty());
        when(parentProfileRepository.findByAccount_Id(any())).thenReturn(Optional.empty());

        service = new DevRoleTestAccountInitializationService(
                userAccountRepository,
                professorProfileRepository,
                studentProfileRepository,
                parentProfileRepository,
                departmentRepository,
                programmeRepository,
                academicYearRepository,
                semesterRepository,
                sectionRepository,
                passwordEncoder,
                environment);
    }

    @Test
    void createsActiveAccountsWithEncodedPasswordsAndMatchingProfiles() {
        service.initializeIfNeeded();

        var accountCaptor = org.mockito.ArgumentCaptor.forClass(UserAccount.class);
        verify(userAccountRepository, org.mockito.Mockito.times(3)).saveAndFlush(accountCaptor.capture());
        assertThat(accountCaptor.getAllValues())
                .anySatisfy(account -> {
                    assertThat(account.getLoginIdentifier())
                            .isEqualTo(DevRoleTestAccountInitializationService.PROFESSOR_LOGIN);
                    assertThat(account.getRole()).isEqualTo("PROFESSOR");
                    assertThat(passwordEncoder.matches(PROFESSOR_PASSWORD, account.getPasswordHash())).isTrue();
                })
                .anySatisfy(account -> {
                    assertThat(account.getLoginIdentifier())
                            .isEqualTo(DevRoleTestAccountInitializationService.STUDENT_LOGIN);
                    assertThat(account.getRole()).isEqualTo("STUDENT");
                    assertThat(passwordEncoder.matches(STUDENT_PASSWORD, account.getPasswordHash())).isTrue();
                })
                .anySatisfy(account -> {
                    assertThat(account.getLoginIdentifier())
                            .isEqualTo(DevRoleTestAccountInitializationService.PARENT_LOGIN);
                    assertThat(account.getRole()).isEqualTo("PARENT");
                    assertThat(passwordEncoder.matches(PARENT_PASSWORD, account.getPasswordHash())).isTrue();
                });
        verify(professorProfileRepository).saveAndFlush(any(ProfessorProfile.class));
        verify(studentProfileRepository).saveAndFlush(any(StudentProfile.class));
        verify(parentProfileRepository).saveAndFlush(any(ParentProfile.class));
    }
}

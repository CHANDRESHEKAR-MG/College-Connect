package com.collegeconnect.service;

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
import com.collegeconnect.security.Role;
import java.time.LocalDate;
import java.time.Year;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("dev & !prod")
public class DevRoleTestAccountInitializationService {

    public static final String PROFESSOR_LOGIN = "professor.test@collegeconnect.local";
    public static final String STUDENT_LOGIN = "student.test@collegeconnect.local";
    public static final String PARENT_LOGIN = "parent.test@collegeconnect.local";

    private static final String PROFESSOR_PASSWORD_VARIABLE =
            "COLLEGECONNECT_DEV_PROFESSOR_INITIAL_PASSWORD";
    private static final String STUDENT_PASSWORD_VARIABLE =
            "COLLEGECONNECT_DEV_STUDENT_INITIAL_PASSWORD";
    private static final String PARENT_PASSWORD_VARIABLE =
            "COLLEGECONNECT_DEV_PARENT_INITIAL_PASSWORD";
    private static final int MINIMUM_PASSWORD_LENGTH = 12;

    private static final String DEPARTMENT_NAME = "CollegeConnect Dev Test Department";
    private static final String PROGRAMME_NAME = "CollegeConnect Dev Test Programme";
    private static final String SEMESTER_NAME = "CollegeConnect Dev Test Semester";
    private static final String SECTION_NAME = "DEV";

    private final UserAccountRepository userAccountRepository;
    private final ProfessorProfileRepository professorProfileRepository;
    private final StudentProfileRepository studentProfileRepository;
    private final ParentProfileRepository parentProfileRepository;
    private final DepartmentRepository departmentRepository;
    private final ProgrammeRepository programmeRepository;
    private final AcademicYearRepository academicYearRepository;
    private final SemesterRepository semesterRepository;
    private final SectionRepository sectionRepository;
    private final PasswordEncoder passwordEncoder;
    private final Environment environment;

    public DevRoleTestAccountInitializationService(
            UserAccountRepository userAccountRepository,
            ProfessorProfileRepository professorProfileRepository,
            StudentProfileRepository studentProfileRepository,
            ParentProfileRepository parentProfileRepository,
            DepartmentRepository departmentRepository,
            ProgrammeRepository programmeRepository,
            AcademicYearRepository academicYearRepository,
            SemesterRepository semesterRepository,
            SectionRepository sectionRepository,
            PasswordEncoder passwordEncoder,
            Environment environment) {
        this.userAccountRepository = userAccountRepository;
        this.professorProfileRepository = professorProfileRepository;
        this.studentProfileRepository = studentProfileRepository;
        this.parentProfileRepository = parentProfileRepository;
        this.departmentRepository = departmentRepository;
        this.programmeRepository = programmeRepository;
        this.academicYearRepository = academicYearRepository;
        this.semesterRepository = semesterRepository;
        this.sectionRepository = sectionRepository;
        this.passwordEncoder = passwordEncoder;
        this.environment = environment;
    }

    @Transactional
    public void initializeIfNeeded() {
        UserAccount professor = findOrCreateAccount(
                PROFESSOR_LOGIN, Role.PROFESSOR, PROFESSOR_PASSWORD_VARIABLE);
        UserAccount student = findOrCreateAccount(
                STUDENT_LOGIN, Role.STUDENT, STUDENT_PASSWORD_VARIABLE);
        UserAccount parent = findOrCreateAccount(
                PARENT_LOGIN, Role.PARENT, PARENT_PASSWORD_VARIABLE);

        Department department = findOrCreateDepartment();
        Programme programme = findOrCreateProgramme(department);
        Semester semester = findOrCreateSemester();
        Section section = findOrCreateSection(programme, semester);

        if (professorProfileRepository.findByAccount_Id(professor.getId()).isEmpty()) {
            professorProfileRepository.saveAndFlush(new ProfessorProfile(
                    professor, "DEV-TEST-PROFESSOR", department, "Development Test Professor"));
        }
        if (studentProfileRepository.findByAccount_Id(student.getId()).isEmpty()) {
            studentProfileRepository.saveAndFlush(new StudentProfile(
                    student,
                    "DEV-TEST-STUDENT",
                    programme,
                    section,
                    "Development Test Student",
                    "ACTIVE"));
        }
        if (parentProfileRepository.findByAccount_Id(parent.getId()).isEmpty()) {
            parentProfileRepository.saveAndFlush(new ParentProfile(parent, "Development Test Parent"));
        }
    }

    private UserAccount findOrCreateAccount(String login, Role role, String passwordVariable) {
        UserAccount existingAccount = userAccountRepository.findByLoginIdentifier(login).orElse(null);
        if (existingAccount != null) {
            if (!role.name().equalsIgnoreCase(existingAccount.getRole())
                    || !"ACTIVE".equalsIgnoreCase(existingAccount.getStatus())) {
                throw new IllegalStateException(
                        "Development test account must be an active " + role.name() + ": " + login);
            }
            return existingAccount;
        }

        String password = environment.getProperty(passwordVariable);
        if (password == null || password.isBlank()) {
            throw new IllegalStateException(passwordVariable + " must be set to create " + role.name());
        }
        if (password.length() < MINIMUM_PASSWORD_LENGTH) {
            throw new IllegalStateException(
                    passwordVariable + " must contain at least " + MINIMUM_PASSWORD_LENGTH + " characters");
        }
        return userAccountRepository.saveAndFlush(
                new UserAccount(login, passwordEncoder.encode(password), role.name(), "ACTIVE"));
    }

    private Department findOrCreateDepartment() {
        return departmentRepository.findByName(DEPARTMENT_NAME)
                .orElseGet(() -> departmentRepository.saveAndFlush(new Department(DEPARTMENT_NAME)));
    }

    private Programme findOrCreateProgramme(Department department) {
        return programmeRepository.findByDepartment_IdAndName(department.getId(), PROGRAMME_NAME)
                .orElseGet(() -> programmeRepository.saveAndFlush(new Programme(department, PROGRAMME_NAME)));
    }

    private Semester findOrCreateSemester() {
        int currentYear = Year.now().getValue();
        String academicYearName = "CollegeConnect Dev Test Year " + currentYear;
        AcademicYear academicYear = academicYearRepository.findByName(academicYearName)
                .orElseGet(() -> {
                    LocalDate startDate = LocalDate.of(currentYear, 1, 1);
                    return academicYearRepository.saveAndFlush(new AcademicYear(
                            academicYearName, startDate, startDate.plusYears(1).minusDays(1)));
                });
        return semesterRepository.findByAcademicYear_IdAndName(academicYear.getId(), SEMESTER_NAME)
                .orElseGet(() -> semesterRepository.saveAndFlush(new Semester(
                        academicYear, SEMESTER_NAME, academicYear.getStartDate(), academicYear.getEndDate())));
    }

    private Section findOrCreateSection(Programme programme, Semester semester) {
        return sectionRepository
                .findByProgramme_IdAndSemester_IdAndName(programme.getId(), semester.getId(), SECTION_NAME)
                .orElseGet(() -> sectionRepository.saveAndFlush(new Section(programme, semester, SECTION_NAME)));
    }
}

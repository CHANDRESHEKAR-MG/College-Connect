package com.collegeconnect.repository;

import com.collegeconnect.entity.Semester;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SemesterRepository extends JpaRepository<Semester, Long> {

    Optional<Semester> findByAcademicYear_IdAndName(Long academicYearId, String name);
}

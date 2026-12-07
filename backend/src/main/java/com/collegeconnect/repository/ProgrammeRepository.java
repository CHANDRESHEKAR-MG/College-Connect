package com.collegeconnect.repository;

import com.collegeconnect.entity.Programme;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProgrammeRepository extends JpaRepository<Programme, Long> {

    Optional<Programme> findByDepartment_IdAndName(Long departmentId, String name);
}

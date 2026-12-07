package com.collegeconnect.repository;

import com.collegeconnect.entity.Section;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SectionRepository extends JpaRepository<Section, Long> {

    Optional<Section> findByProgramme_IdAndSemester_IdAndName(Long programmeId, Long semesterId, String name);
}

package com.collegeconnect.dto;

import java.util.List;

public record StudentOptionsResponse(
        List<DepartmentOption> departments,
        List<ProgrammeOption> programmes,
        List<SemesterOption> semesters,
        List<SectionOption> sections) {

    public record DepartmentOption(Long id, String name) {}
    public record ProgrammeOption(Long id, Long departmentId, String name) {}
    public record SemesterOption(Long id, String name, String academicYear) {}
    public record SectionOption(
            Long id, Long programmeId, Long semesterId, String name) {}
}

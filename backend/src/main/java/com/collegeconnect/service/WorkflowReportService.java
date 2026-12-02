package com.collegeconnect.service;

import com.collegeconnect.dto.WorkflowReportRow;
import com.collegeconnect.repository.AbsenceCaseRepository;
import com.collegeconnect.repository.LeaveRequestRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class WorkflowReportService {

    private final AbsenceCaseRepository absenceCaseRepository;
    private final LeaveRequestRepository leaveRequestRepository;

    public WorkflowReportService(
            AbsenceCaseRepository absenceCaseRepository,
            LeaveRequestRepository leaveRequestRepository) {
        this.absenceCaseRepository = absenceCaseRepository;
        this.leaveRequestRepository = leaveRequestRepository;
    }

    @Transactional(readOnly = true)
    public List<WorkflowReportRow> adminReport(LocalDate startDate, LocalDate endDate) {
        validateRange(startDate, endDate);
        List<WorkflowReportRow> rows = new ArrayList<>();
        absenceCaseRepository.findAllByOrderByCreatedAtDesc().stream()
                .filter(absence -> inRange(
                        absence.getCreatedAt().atOffset(ZoneOffset.UTC).toLocalDate(),
                        startDate,
                        endDate))
                .forEach(absence -> rows.add(new WorkflowReportRow(
                        absence.getId(),
                        "ABSENCE",
                        absence.getAttendance().getStudent().getId(),
                        absence.getAttendance().getStudent().getDisplayName(),
                        absence.getStatus(),
                        absence.getAttendance().getSession().getSessionDate(),
                        absence.getAttendance().getSession().getSessionDate(),
                        absence.getCreatedAt())));
        leaveRequestRepository.findAllByOrderBySubmittedAtDesc().stream()
                .filter(leave -> !leave.getEndDate().isBefore(startDate)
                        && !leave.getStartDate().isAfter(endDate))
                .forEach(leave -> rows.add(new WorkflowReportRow(
                        leave.getId(),
                        "LEAVE",
                        leave.getStudent().getId(),
                        leave.getStudent().getDisplayName(),
                        leave.getStatus(),
                        leave.getStartDate(),
                        leave.getEndDate(),
                        leave.getSubmittedAt())));
        return limit(rows);
    }

    @Transactional(readOnly = true)
    public List<WorkflowReportRow> professorReport(
            Long professorAccountId, LocalDate startDate, LocalDate endDate) {
        validateRange(startDate, endDate);
        List<WorkflowReportRow> rows = new ArrayList<>();
        absenceCaseRepository.findAssignedToProfessor(professorAccountId).stream()
                .filter(absence -> inRange(
                        absence.getCreatedAt().atOffset(ZoneOffset.UTC).toLocalDate(),
                        startDate,
                        endDate))
                .forEach(absence -> rows.add(new WorkflowReportRow(
                        absence.getId(),
                        "ABSENCE",
                        absence.getAttendance().getStudent().getId(),
                        absence.getAttendance().getStudent().getDisplayName(),
                        absence.getStatus(),
                        absence.getAttendance().getSession().getSessionDate(),
                        absence.getAttendance().getSession().getSessionDate(),
                        absence.getCreatedAt())));
        leaveRequestRepository.findAssignedToProfessor(professorAccountId).stream()
                .filter(leave -> !leave.getEndDate().isBefore(startDate)
                        && !leave.getStartDate().isAfter(endDate))
                .forEach(leave -> rows.add(new WorkflowReportRow(
                        leave.getId(),
                        "LEAVE",
                        leave.getStudent().getId(),
                        leave.getStudent().getDisplayName(),
                        leave.getStatus(),
                        leave.getStartDate(),
                        leave.getEndDate(),
                        leave.getSubmittedAt())));
        return limit(rows);
    }

    private void validateRange(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null || endDate.isBefore(startDate)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Start date must be on or before end date");
        }
        if (java.time.temporal.ChronoUnit.DAYS.between(startDate, endDate) > 366) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Workflow report range cannot exceed 366 days");
        }
    }

    private boolean inRange(LocalDate date, LocalDate startDate, LocalDate endDate) {
        return !date.isBefore(startDate) && !date.isAfter(endDate);
    }

    private List<WorkflowReportRow> limit(List<WorkflowReportRow> rows) {
        if (rows.size() > 5000) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Workflow report exceeds 5,000 rows");
        }
        return rows;
    }
}

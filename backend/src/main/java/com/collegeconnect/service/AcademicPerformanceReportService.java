package com.collegeconnect.service;

import com.collegeconnect.dto.AcademicPerformanceReportRow;
import com.collegeconnect.entity.CieMark;
import com.collegeconnect.entity.SeeMark;
import com.collegeconnect.repository.CieMarkRepository;
import com.collegeconnect.repository.SeeMarkRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AcademicPerformanceReportService {

    private final CieMarkRepository cieMarkRepository;
    private final SeeMarkRepository seeMarkRepository;

    public AcademicPerformanceReportService(
            CieMarkRepository cieMarkRepository,
            SeeMarkRepository seeMarkRepository) {
        this.cieMarkRepository = cieMarkRepository;
        this.seeMarkRepository = seeMarkRepository;
    }

    @Transactional(readOnly = true)
    public List<AcademicPerformanceReportRow> report(LocalDate startDate, LocalDate endDate) {
        validateRange(startDate, endDate);
        List<AcademicPerformanceReportRow> rows = new ArrayList<>();
        for (CieMark mark : cieMarkRepository.findAll()) {
            var assessment = mark.getAssessment();
            if (!inRange(assessment.getPublishedAt(), startDate, endDate)
                    || mark.getPublishedRevisionNumber() == null) {
                continue;
            }
            rows.add(new AcademicPerformanceReportRow(
                    "CIE",
                    assessment.getId(),
                    assessment.getName(),
                    mark.getStudent().getId(),
                    mark.getStudent().getDisplayName(),
                    assessment.getOffering().getSubject().getCode(),
                    assessment.getOffering().getSubject().getName(),
                    mark.getMarks().toPlainString(),
                    mark.getMarks(),
                    assessment.getMaximumMarks(),
                    true));
        }
        for (SeeMark mark : seeMarkRepository.findAll()) {
            var assessment = mark.getAssessment();
            if (!inRange(assessment.getPublishedAt(), startDate, endDate)
                    || mark.getPublishedRevisionNumber() == null) {
                continue;
            }
            BigDecimal numericValue;
            try {
                numericValue = new BigDecimal(mark.getResultValue());
            } catch (NumberFormatException exception) {
                numericValue = null;
            }
            rows.add(new AcademicPerformanceReportRow(
                    "SEE",
                    assessment.getId(),
                    assessment.getName(),
                    mark.getStudent().getId(),
                    mark.getStudent().getDisplayName(),
                    assessment.getOffering().getSubject().getCode(),
                    assessment.getOffering().getSubject().getName(),
                    mark.getResultValue(),
                    numericValue,
                    null,
                    true));
        }
        if (rows.size() > 5000) {
            throw new ResponseStatusException(
                    HttpStatus.PAYLOAD_TOO_LARGE, "Academic report exceeds 5000 rows");
        }
        return rows;
    }

    private void validateRange(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null || endDate.isBefore(startDate)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Start date must be on or before end date");
        }
    }

    private boolean inRange(java.time.Instant publishedAt, LocalDate startDate, LocalDate endDate) {
        if (publishedAt == null) {
            return false;
        }
        LocalDate date = publishedAt.atOffset(ZoneOffset.UTC).toLocalDate();
        return !date.isBefore(startDate) && !date.isAfter(endDate);
    }
}

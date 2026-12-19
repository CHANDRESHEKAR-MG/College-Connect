package com.collegeconnect.dto;

import java.time.Instant;

public record PublishedMarkResponse(
        String assessmentType,
        Long assessmentId,
        String assessmentName,
        String subjectCode,
        String subjectName,
        String value,
        Integer publishedRevision,
        String maximumMarks,
        Instant publishedAt) {

    public PublishedMarkResponse(
            String assessmentType,
            Long assessmentId,
            String assessmentName,
            String subjectCode,
            String subjectName,
            String value,
            Integer publishedRevision) {
        this(assessmentType, assessmentId, assessmentName, subjectCode, subjectName, value, publishedRevision, null, null);
    }

    public PublishedMarkResponse(
            String assessmentType,
            Long assessmentId,
            String assessmentName,
            String subjectCode,
            String subjectName,
            String value,
            Integer publishedRevision,
            String maximumMarks) {
        this(
                assessmentType,
                assessmentId,
                assessmentName,
                subjectCode,
                subjectName,
                value,
                publishedRevision,
                maximumMarks,
                null);
    }
}

package com.wisefi.api.class_management.dto.request;

public record CreateClassRequest(
        String name,
        String subjectLevel,
        String academicYear,
        String term,
        String submissionRule,
        String defaultRubric
) {}

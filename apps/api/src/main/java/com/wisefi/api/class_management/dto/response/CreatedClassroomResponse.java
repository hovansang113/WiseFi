package com.wisefi.api.class_management.dto.response;

public record CreatedClassroomResponse(
        long id,
        String name,
        String joinCode,
        String inviteUrl,
        String qrCodeDataUri,
        String subjectLevel,
        String academicYear,
        String term,
        String submissionRule,
        String defaultRubric
) {}

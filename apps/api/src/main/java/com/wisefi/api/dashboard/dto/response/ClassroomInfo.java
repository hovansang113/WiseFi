package com.wisefi.api.dashboard.dto.response;

public record ClassroomInfo(
        String subjectLevel,
        String academicYear,
        String term,
        String joinCode,
        String inviteUrl,
        boolean replacedLegacyCode
) {}

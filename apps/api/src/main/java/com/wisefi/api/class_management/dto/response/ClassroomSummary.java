package com.wisefi.api.class_management.dto.response;

import java.time.Instant;

public record ClassroomSummary(long id, String name, long studentCount, Instant createdAt,
        String subjectLevel, String academicYear, String term) {}

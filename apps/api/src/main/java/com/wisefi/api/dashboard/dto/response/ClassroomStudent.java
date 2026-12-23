package com.wisefi.api.dashboard.dto.response;

import java.time.Instant;

public record ClassroomStudent(long id, String name, String email, Instant joinedAt) {}

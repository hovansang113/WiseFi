package com.wisefi.api.proctor.dto;

import java.time.Instant;

public record ProctorEvidenceAccessResponse(String url, Instant expiresAt) {
}

package com.outliers.dto.response;

import java.time.Instant;

public record VerificationResponse(Instant sentAt, Instant expiresAt, boolean emailed) {
}

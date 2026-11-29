package com.outliers.dto.response;

import java.time.Instant;

public record ReadReceiptResponse(Long userId, Instant readAt) {
}

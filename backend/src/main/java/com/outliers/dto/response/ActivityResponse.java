package com.outliers.dto.response;

import com.outliers.util.enums.ActivityType;

import java.time.Instant;

public record ActivityResponse(ActivityType type, String title, Instant at) {
}

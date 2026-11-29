package com.outliers.dto.request;

import jakarta.validation.constraints.NotNull;

public record ConnectionRequest(@NotNull Long userId) {
}

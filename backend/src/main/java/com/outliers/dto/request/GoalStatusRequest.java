package com.outliers.dto.request;

import com.outliers.util.enums.GoalStatus;
import jakarta.validation.constraints.NotNull;

public record GoalStatusRequest(@NotNull GoalStatus status) {
}

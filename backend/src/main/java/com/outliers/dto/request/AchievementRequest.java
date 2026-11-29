package com.outliers.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AchievementRequest(@NotNull Long menteeId,
                                 @NotBlank @Size(max = 120) String title,
                                 @Size(max = 1000) String description,
                                 String icon) {
}

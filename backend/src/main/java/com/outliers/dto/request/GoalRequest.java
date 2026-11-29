package com.outliers.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record GoalRequest(Long menteeId,
                          @NotBlank @Size(max = 200) String title,
                          @Size(max = 2000) String description,
                          LocalDate targetDate) {
}

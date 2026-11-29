package com.outliers.dto.request;

import com.outliers.util.enums.StepKind;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record EventStepRequest(Long id,
                               @NotBlank @Size(max = 160) String title,
                               @Size(max = 1000) String description,
                               @NotNull StepKind kind,
                               @Min(1) @Max(100) int xp) {
}

package com.outliers.dto.response;

import com.outliers.util.enums.StepKind;
import lombok.Builder;

@Builder
public record StepResponse(Long id, String title, String description, StepKind kind, int xp, boolean done,
                           int doneCount) {
}

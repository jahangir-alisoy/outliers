package com.outliers.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record EventParticipantsRequest(@NotEmpty @Size(max = 100) List<@NotNull Long> userIds) {
}

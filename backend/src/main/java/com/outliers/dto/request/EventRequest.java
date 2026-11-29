package com.outliers.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public record EventRequest(@NotBlank @Size(max = 120) String title,
                           @Size(max = 2000) String description,
                           @Size(max = 24) String icon,
                           @NotNull LocalDate startDate,
                           LocalDate endDate,
                           @Size(max = 100) List<Long> participantIds,
                           @Size(max = 30) List<@Valid @NotNull EventStepRequest> steps,
                           boolean dailyReminder,
                           boolean awardAchievement,
                           Boolean openToJoin) {
}

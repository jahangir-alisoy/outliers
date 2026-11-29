package com.outliers.dto.request;

import com.outliers.util.enums.TaskPriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public record TaskRequest(List<Long> menteeIds,
                          @NotBlank @Size(max = 200) String title,
                          @Size(max = 4000) String description,
                          LocalDate dueDate,
                          TaskPriority priority,
                          Long goalId) {
}

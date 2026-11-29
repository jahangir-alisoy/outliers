package com.outliers.dto.request;

import jakarta.validation.constraints.Size;

public record ReminderRequest(@Size(max = 1000) String message, boolean everyone) {
}

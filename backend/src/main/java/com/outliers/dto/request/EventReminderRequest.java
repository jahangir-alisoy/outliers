package com.outliers.dto.request;

import jakarta.validation.constraints.Size;

public record EventReminderRequest(@Size(max = 1000) String message) {
}

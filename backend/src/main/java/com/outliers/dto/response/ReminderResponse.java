package com.outliers.dto.response;

import java.util.List;

public record ReminderResponse(int sent, List<TaskResponse> tasks) {
}

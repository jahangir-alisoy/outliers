package com.outliers.dto.response;

import com.outliers.model.Goal;
import com.outliers.model.Task;
import com.outliers.util.enums.TaskPriority;
import com.outliers.util.enums.TaskStatus;
import lombok.Builder;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Builder
public record TaskResponse(Long id, UserSummaryResponse mentor, UserSummaryResponse mentee, Long goalId,
                           String goalTitle, String title, String description, LocalDate dueDate,
                           TaskPriority priority, TaskStatus status, String feedback, Instant createdAt,
                           Instant completedAt, Instant lastReminderAt, String batchId, int groupSize,
                           List<SubmissionResponse> submissions) {
    public static TaskResponse from(Task task, int groupSize) {
        Goal goal = task.getGoal();
        return TaskResponse.builder()
                .id(task.getId())
                .mentor(UserSummaryResponse.from(task.getMentor()))
                .mentee(UserSummaryResponse.from(task.getMentee()))
                .goalId(goal == null ? null : goal.getId())
                .goalTitle(goal == null ? null : goal.getTitle())
                .title(task.getTitle())
                .description(task.getDescription())
                .dueDate(task.getDueDate())
                .priority(task.getPriority())
                .status(task.getStatus())
                .feedback(task.getFeedback())
                .createdAt(task.getCreatedAt())
                .completedAt(task.getCompletedAt())
                .lastReminderAt(task.getLastReminderAt())
                .batchId(task.getBatchId())
                .groupSize(groupSize)
                .submissions(task.getSubmissions().stream().map(SubmissionResponse::from).toList())
                .build();
    }
}

package com.outliers.dto.response;

import com.outliers.model.Goal;
import com.outliers.model.Task;
import com.outliers.util.enums.GoalStatus;
import com.outliers.util.enums.TaskStatus;
import lombok.Builder;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Builder
public record GoalResponse(Long id, Long menteeId, UserSummaryResponse createdBy, String title, String description,
                           LocalDate targetDate, GoalStatus status, int tasksTotal, int tasksDone, int progress,
                           Instant createdAt, Instant achievedAt) {
    private static final int COMPLETE = 100;

    public static GoalResponse from(Goal goal, List<Task> tasks) {
        int total = tasks.size();
        int done = (int) tasks.stream().filter(task -> task.getStatus() == TaskStatus.DONE).count();
        return GoalResponse.builder()
                .id(goal.getId())
                .menteeId(goal.getMentee().getId())
                .createdBy(UserSummaryResponse.from(goal.getCreatedBy()))
                .title(goal.getTitle())
                .description(goal.getDescription())
                .targetDate(goal.getTargetDate())
                .status(goal.getStatus())
                .tasksTotal(total)
                .tasksDone(done)
                .progress(progress(goal, total, done))
                .createdAt(goal.getCreatedAt())
                .achievedAt(goal.getAchievedAt())
                .build();
    }

    private static int progress(Goal goal, int total, int done) {
        if (goal.getStatus() == GoalStatus.ACHIEVED) {
            return COMPLETE;
        }
        return total == 0 ? 0 : Math.round(done * (float) COMPLETE / total);
    }
}

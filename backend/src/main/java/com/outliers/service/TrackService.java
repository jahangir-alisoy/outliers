package com.outliers.service;

import com.outliers.dto.response.AchievementResponse;
import com.outliers.dto.response.ActivityResponse;
import com.outliers.dto.response.GoalResponse;
import com.outliers.dto.response.MenteeCardResponse;
import com.outliers.dto.response.TaskResponse;
import com.outliers.dto.response.TrackResponse;
import com.outliers.dto.response.TrackStatsResponse;
import com.outliers.dto.response.UserSummaryResponse;
import com.outliers.dto.response.WeekResponse;
import com.outliers.handler.exception.BadRequestException;
import com.outliers.handler.exception.NotFoundException;
import com.outliers.model.Achievement;
import com.outliers.model.Goal;
import com.outliers.model.Task;
import com.outliers.model.User;
import com.outliers.repository.AchievementRepository;
import com.outliers.repository.GoalRepository;
import com.outliers.repository.TaskRepository;
import com.outliers.repository.UserRepository;
import com.outliers.security.CurrentUser;
import com.outliers.util.enums.ActivityType;
import com.outliers.util.enums.ErrorCode;
import com.outliers.util.enums.GoalStatus;
import com.outliers.util.enums.Role;
import com.outliers.util.enums.TaskStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TrackService {
    private static final int UPCOMING_LIMIT = 5;
    private static final int ACTIVITY_LIMIT = 20;
    private static final int WEEKS = 8;
    private static final float PERCENT = 100f;

    private final CurrentUser currentUser;
    private final UserRepository userRepository;
    private final TaskRepository taskRepository;
    private final GoalRepository goalRepository;
    private final AchievementRepository achievementRepository;
    private final AccessService accessService;

    @Transactional(readOnly = true)
    public TrackResponse track(Long menteeId) {
        User viewer = currentUser.get();
        Long id = menteeId != null ? menteeId : viewer.getId();
        accessService.requireTrackAccess(viewer, id);
        User mentee = userRepository.findById(id).orElseThrow(NotFoundException::new);
        if (mentee.getRole() != Role.MENTEE) {
            throw new BadRequestException(ErrorCode.NOT_MENTEE);
        }
        List<Task> tasks = taskRepository.findByMentee_IdOrderByCreatedAtDesc(id);
        List<Goal> goals = goalRepository.findByMentee_IdOrderByCreatedAtDesc(id);
        List<Achievement> achievements = achievementRepository.findByMentee_IdOrderByCreatedAtDesc(id);
        Map<Long, List<Task>> tasksByGoal = GoalService.tasksByGoal(tasks);
        return TrackResponse.builder()
                .mentee(UserSummaryResponse.from(mentee))
                .stats(stats(tasks, goals, achievements.size()))
                .goals(goals.stream()
                        .map(goal -> GoalResponse.from(goal, tasksByGoal.getOrDefault(goal.getId(), List.of())))
                        .toList())
                .achievements(achievements.stream().map(AchievementResponse::from).toList())
                .activity(activity(tasks, goals, achievements))
                .weeks(weeks(tasks))
                .upcoming(upcoming(tasks))
                .build();
    }

    @Transactional(readOnly = true)
    public List<MenteeCardResponse> mentees() {
        User mentor = currentUser.get();
        accessService.requireMentor(mentor);
        return accessService.mentees(mentor.getId()).stream()
                .map(mentee -> new MenteeCardResponse(UserSummaryResponse.from(mentee), stats(
                        taskRepository.findByMentee_IdOrderByCreatedAtDesc(mentee.getId()),
                        goalRepository.findByMentee_IdOrderByCreatedAtDesc(mentee.getId()),
                        achievementRepository.findByMentee_IdOrderByCreatedAtDesc(mentee.getId()).size())))
                .toList();
    }

    private static TrackStatsResponse stats(List<Task> tasks, List<Goal> goals, int achievementCount) {
        LocalDate today = LocalDate.now();
        Map<TaskStatus, Long> byStatus = tasks.stream()
                .collect(Collectors.groupingBy(Task::getStatus, () -> new EnumMap<>(TaskStatus.class), Collectors.counting()));
        int done = count(byStatus, TaskStatus.DONE);
        int overdue = (int) tasks.stream()
                .filter(task -> task.getStatus() != TaskStatus.DONE)
                .filter(task -> task.getDueDate() != null && task.getDueDate().isBefore(today))
                .count();
        int achieved = (int) goals.stream().filter(goal -> goal.getStatus() == GoalStatus.ACHIEVED).count();
        return TrackStatsResponse.builder()
                .tasksTotal(tasks.size())
                .tasksDone(done)
                .tasksInProgress(count(byStatus, TaskStatus.IN_PROGRESS))
                .tasksTodo(count(byStatus, TaskStatus.TODO))
                .tasksSubmitted(count(byStatus, TaskStatus.SUBMITTED))
                .tasksOverdue(overdue)
                .goalsActive(goals.size() - achieved)
                .goalsAchieved(achieved)
                .achievements(achievementCount)
                .completion(tasks.isEmpty() ? 0 : Math.round(done * PERCENT / tasks.size()))
                .build();
    }

    private static int count(Map<TaskStatus, Long> byStatus, TaskStatus status) {
        return byStatus.getOrDefault(status, 0L).intValue();
    }

    private static List<TaskResponse> upcoming(List<Task> tasks) {
        return tasks.stream()
                .filter(task -> task.getStatus() != TaskStatus.DONE)
                .sorted(Comparator.comparing(Task::getDueDate, Comparator.nullsLast(Comparator.naturalOrder())))
                .limit(UPCOMING_LIMIT)
                .map(task -> TaskResponse.from(task, 1))
                .toList();
    }

    private static List<ActivityResponse> activity(List<Task> tasks, List<Goal> goals, List<Achievement> achievements) {
        List<ActivityResponse> activity = new ArrayList<>();
        for (Task task : tasks) {
            activity.add(new ActivityResponse(ActivityType.TASK_ASSIGNED, task.getTitle(), task.getCreatedAt()));
            if (task.getCompletedAt() != null) {
                activity.add(new ActivityResponse(ActivityType.TASK_DONE, task.getTitle(), task.getCompletedAt()));
            }
        }
        for (Goal goal : goals) {
            activity.add(new ActivityResponse(ActivityType.GOAL_SET, goal.getTitle(), goal.getCreatedAt()));
            if (goal.getAchievedAt() != null) {
                activity.add(new ActivityResponse(ActivityType.GOAL_ACHIEVED, goal.getTitle(), goal.getAchievedAt()));
            }
        }
        achievements.forEach(achievement -> activity.add(
                new ActivityResponse(ActivityType.ACHIEVEMENT, achievement.getTitle(), achievement.getCreatedAt())));
        return activity.stream()
                .sorted(Comparator.comparing(ActivityResponse::at).reversed())
                .limit(ACTIVITY_LIMIT)
                .toList();
    }

    private static List<WeekResponse> weeks(List<Task> tasks) {
        ZoneId zone = ZoneId.systemDefault();
        LocalDate monday = LocalDate.now(zone).with(DayOfWeek.MONDAY);
        List<LocalDate> completed = tasks.stream()
                .filter(task -> task.getCompletedAt() != null)
                .map(task -> LocalDate.ofInstant(task.getCompletedAt(), zone))
                .toList();
        List<WeekResponse> weeks = new ArrayList<>();
        for (int index = WEEKS - 1; index >= 0; index--) {
            LocalDate start = monday.minusWeeks(index);
            LocalDate end = start.plusWeeks(1);
            int done = (int) completed.stream().filter(date -> !date.isBefore(start) && date.isBefore(end)).count();
            weeks.add(new WeekResponse(start, done));
        }
        return weeks;
    }
}

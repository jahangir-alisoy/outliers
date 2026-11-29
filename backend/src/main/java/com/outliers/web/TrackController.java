package com.outliers.web;

import com.outliers.handler.exception.BadRequestException;
import com.outliers.handler.exception.ForbiddenException;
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
import com.outliers.service.Access;
import com.outliers.util.enums.ErrorCode;
import com.outliers.util.enums.GoalStatus;
import com.outliers.util.enums.Role;
import com.outliers.util.enums.TaskStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/track")
public class TrackController {
    public record Stats(int tasksTotal, int tasksDone, int tasksInProgress, int tasksTodo, int tasksSubmitted,
                        int tasksOverdue, int goalsActive, int goalsAchieved, int achievements, int completion) {}

    public record Activity(String type, String title, Instant at) {}

    public record Week(LocalDate start, int done) {}

    public record TrackDto(Dtos.UserLite mentee, Stats stats, List<Dtos.GoalDto> goals,
                           List<Dtos.AchievementDto> achievements, List<Activity> activity, List<Week> weeks,
                           List<Dtos.TaskDto> upcoming) {}

    public record MenteeCard(Dtos.UserLite mentee, Stats stats) {}

    private final CurrentUser current;
    private final UserRepository users;
    private final TaskRepository tasks;
    private final GoalRepository goals;
    private final AchievementRepository achievements;
    private final Access access;

    public TrackController(CurrentUser current, UserRepository users, TaskRepository tasks, GoalRepository goals,
                           AchievementRepository achievements, Access access) {
        this.current = current;
        this.users = users;
        this.tasks = tasks;
        this.goals = goals;
        this.achievements = achievements;
        this.access = access;
    }

    @GetMapping
    public TrackDto track(@RequestParam(required = false) Long menteeId) {
        User me = current.get();
        Long id = menteeId != null ? menteeId : me.getId();
        access.requireTrackAccess(me, id);
        User mentee = users.findById(id).orElseThrow(NotFoundException::new);
        if (mentee.getRole() != Role.MENTEE) throw new BadRequestException(ErrorCode.NOT_MENTEE);

        List<Task> ts = tasks.findByMentee_IdOrderByCreatedAtDesc(id);
        List<Goal> gs = goals.findByMentee_IdOrderByCreatedAtDesc(id);
        List<Achievement> as = achievements.findByMentee_IdOrderByCreatedAtDesc(id);

        Map<Long, List<Task>> byGoal = ts.stream().filter(t -> t.getGoal() != null)
                .collect(Collectors.groupingBy(t -> t.getGoal().getId()));
        List<Dtos.GoalDto> goalDtos = gs.stream().map(g -> Dtos.goal(g, byGoal.getOrDefault(g.getId(), List.of()))).toList();
        List<Dtos.TaskDto> upcoming = ts.stream()
                .filter(t -> t.getStatus() != TaskStatus.DONE)
                .sorted(Comparator.comparing(Task::getDueDate, Comparator.nullsLast(Comparator.<LocalDate>naturalOrder())))
                .limit(5)
                .map(Dtos::task)
                .toList();

        return new TrackDto(Dtos.lite(mentee), stats(ts, gs, as.size()), goalDtos,
                as.stream().map(Dtos::achievement).toList(), activity(ts, gs, as), weeks(ts), upcoming);
    }

    @GetMapping("/mentees")
    public List<MenteeCard> mentees() {
        User me = current.get();
        if (me.getRole() != Role.MENTOR) throw new ForbiddenException();
        return access.mentees(me.getId()).stream().map(mentee -> {
            List<Task> ts = tasks.findByMentee_IdOrderByCreatedAtDesc(mentee.getId());
            List<Goal> gs = goals.findByMentee_IdOrderByCreatedAtDesc(mentee.getId());
            int count = achievements.findByMentee_IdOrderByCreatedAtDesc(mentee.getId()).size();
            return new MenteeCard(Dtos.lite(mentee), stats(ts, gs, count));
        }).toList();
    }

    static Stats stats(List<Task> ts, List<Goal> gs, int achievementCount) {
        LocalDate today = LocalDate.now();
        int done = 0, inProgress = 0, todo = 0, submitted = 0, overdue = 0;
        for (Task t : ts) {
            switch (t.getStatus()) {
                case DONE -> done++;
                case IN_PROGRESS -> inProgress++;
                case TODO -> todo++;
                case SUBMITTED -> submitted++;
            }
            if (t.getStatus() != TaskStatus.DONE && t.getDueDate() != null && t.getDueDate().isBefore(today)) overdue++;
        }
        int achieved = (int) gs.stream().filter(g -> g.getStatus() == GoalStatus.ACHIEVED).count();
        int completion = ts.isEmpty() ? 0 : Math.round(done * 100f / ts.size());
        return new Stats(ts.size(), done, inProgress, todo, submitted, overdue, gs.size() - achieved, achieved,
                achievementCount, completion);
    }

    private static List<Activity> activity(List<Task> ts, List<Goal> gs, List<Achievement> as) {
        List<Activity> list = new ArrayList<>();
        for (Task t : ts) {
            list.add(new Activity("TASK_ASSIGNED", t.getTitle(), t.getCreatedAt()));
            if (t.getCompletedAt() != null) list.add(new Activity("TASK_DONE", t.getTitle(), t.getCompletedAt()));
        }
        for (Goal g : gs) {
            list.add(new Activity("GOAL_SET", g.getTitle(), g.getCreatedAt()));
            if (g.getAchievedAt() != null) list.add(new Activity("GOAL_ACHIEVED", g.getTitle(), g.getAchievedAt()));
        }
        for (Achievement a : as) list.add(new Activity("ACHIEVEMENT", a.getTitle(), a.getCreatedAt()));
        list.sort(Comparator.comparing(Activity::at).reversed());
        return list.size() > 20 ? List.copyOf(list.subList(0, 20)) : list;
    }

    private static List<Week> weeks(List<Task> ts) {
        ZoneId zone = ZoneId.systemDefault();
        LocalDate monday = LocalDate.now(zone).with(DayOfWeek.MONDAY);
        List<LocalDate> completed = ts.stream()
                .filter(t -> t.getCompletedAt() != null)
                .map(t -> LocalDate.ofInstant(t.getCompletedAt(), zone))
                .toList();
        List<Week> out = new ArrayList<>();
        for (int i = 7; i >= 0; i--) {
            LocalDate start = monday.minusWeeks(i);
            LocalDate end = start.plusWeeks(1);
            int count = (int) completed.stream().filter(d -> !d.isBefore(start) && d.isBefore(end)).count();
            out.add(new Week(start, count));
        }
        return out;
    }
}

package com.outliers.web;

import com.outliers.model.Goal;
import com.outliers.model.Task;
import com.outliers.model.User;
import com.outliers.repo.GoalRepository;
import com.outliers.repo.TaskRepository;
import com.outliers.repo.UserRepository;
import com.outliers.security.CurrentUser;
import com.outliers.service.Access;
import com.outliers.service.Notifier;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/tasks")
public class TaskController {
    /** menteeIds is used when creating (one, several or all mentees); it is ignored when editing. */
    public record TaskRequest(List<Long> menteeIds, @NotBlank @Size(max = 200) String title,
                              @Size(max = 4000) String description, LocalDate dueDate, Task.Priority priority,
                              Long goalId) {}

    public record StatusRequest(@NotNull Task.Status status, @Size(max = 2000) String note) {}

    private final CurrentUser current;
    private final UserRepository users;
    private final TaskRepository tasks;
    private final GoalRepository goals;
    private final Access access;
    private final Notifier notifier;

    public TaskController(CurrentUser current, UserRepository users, TaskRepository tasks, GoalRepository goals,
                          Access access, Notifier notifier) {
        this.current = current;
        this.users = users;
        this.tasks = tasks;
        this.goals = goals;
        this.access = access;
        this.notifier = notifier;
    }

    /** Mentee: tasks assigned to me. Mentor: tasks I assigned (optionally for one mentee). */
    @GetMapping
    public List<Dtos.TaskDto> list(@RequestParam(required = false) Long menteeId) {
        User me = current.get();
        List<Task> list;
        if (me.getRole() == User.Role.MENTEE) list = tasks.findByMentee_IdOrderByCreatedAtDesc(me.getId());
        else if (menteeId != null) list = tasks.findByMentor_IdAndMentee_IdOrderByCreatedAtDesc(me.getId(), menteeId);
        else list = tasks.findByMentor_IdOrderByCreatedAtDesc(me.getId());
        Map<String, Long> groups = groupSizes(list);
        return list.stream().map(t -> Dtos.task(t, t.getBatchId() == null ? 1 : groups.getOrDefault(t.getBatchId(), 1L).intValue())).toList();
    }

    /** Creates one task per selected mentee. Tasks sent together share a batch id. */
    @PostMapping
    @Transactional
    public List<Dtos.TaskDto> create(@Valid @RequestBody TaskRequest r) {
        User me = mentor();
        List<Long> ids = r.menteeIds() == null ? List.of() : r.menteeIds().stream().filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) throw Access.bad("mentee_required");
        if (r.goalId() != null && ids.size() != 1) throw Access.bad("goal_single_mentee");
        ids.forEach(id -> access.requireMentorOf(me.getId(), id));

        String batchId = ids.size() > 1 ? UUID.randomUUID().toString() : null;
        List<Task> created = new ArrayList<>();
        for (Long menteeId : ids) {
            Task t = new Task();
            t.setMentor(me);
            t.setMentee(users.findById(menteeId).orElseThrow(Access::notFound));
            t.setBatchId(batchId);
            apply(t, r);
            created.add(tasks.save(t));
        }
        created.forEach(notifier::taskAssigned);
        return created.stream().map(t -> Dtos.task(t, created.size())).toList();
    }

    @PutMapping("/{id}")
    public Dtos.TaskDto update(@PathVariable Long id, @Valid @RequestBody TaskRequest r) {
        Task t = owned(id);
        apply(t, r);
        return dto(tasks.save(t));
    }

    /**
     * Mentee may move between TODO / IN_PROGRESS / SUBMITTED (not out of DONE).
     * Mentor may set any status — approving (DONE) and requesting changes are mentor-only.
     */
    @PatchMapping("/{id}/status")
    public Dtos.TaskDto status(@PathVariable Long id, @Valid @RequestBody StatusRequest r) {
        User me = current.get();
        Task t = tasks.findById(id).orElseThrow(Access::notFound);
        boolean isMentor = t.getMentor().getId().equals(me.getId());
        boolean isMentee = t.getMentee().getId().equals(me.getId());
        if (!isMentor && !isMentee) throw Access.forbidden();

        Task.Status prev = t.getStatus();
        if (isMentor) {
            if (r.note() != null && !r.note().isBlank()) t.setFeedback(r.note().trim());
        } else {
            if (r.status() == Task.Status.DONE || prev == Task.Status.DONE) throw Access.forbidden();
            if (r.status() == Task.Status.SUBMITTED) t.setSubmissionNote(Access.clean(r.note()));
        }
        t.setStatus(r.status());
        t.setCompletedAt(r.status() == Task.Status.DONE ? (prev == Task.Status.DONE ? t.getCompletedAt() : Instant.now()) : null);
        tasks.save(t);

        if (isMentee && r.status() == Task.Status.SUBMITTED && prev != Task.Status.SUBMITTED) notifier.taskSubmitted(t);
        if (isMentor && prev == Task.Status.SUBMITTED && r.status() != Task.Status.SUBMITTED) {
            notifier.taskReviewed(t, r.status() == Task.Status.DONE);
        }
        return dto(t);
    }

    /** Mentor-only: email the mentee a reminder right now. */
    @PostMapping("/{id}/remind")
    public Dtos.TaskDto remind(@PathVariable Long id) {
        Task t = owned(id);
        if (t.getStatus() == Task.Status.DONE) throw Access.bad("bad_request");
        if (t.getLastReminderAt() != null && t.getLastReminderAt().isAfter(Instant.now().minus(5, ChronoUnit.MINUTES))) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "too_soon");
        }
        t.setLastReminderAt(Instant.now());
        tasks.save(t);
        notifier.taskReminder(t);
        return dto(t);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        tasks.delete(owned(id));
    }

    private Dtos.TaskDto dto(Task t) {
        return Dtos.task(t, t.getBatchId() == null ? 1 : (int) tasks.countByBatchId(t.getBatchId()));
    }

    private Map<String, Long> groupSizes(Collection<Task> list) {
        Set<String> ids = list.stream().map(Task::getBatchId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<String, Long> sizes = new HashMap<>();
        if (!ids.isEmpty()) {
            for (Object[] row : tasks.countByBatchIds(ids)) sizes.put((String) row[0], (Long) row[1]);
        }
        return sizes;
    }

    private User mentor() {
        User me = current.get();
        if (me.getRole() != User.Role.MENTOR) throw Access.forbidden();
        return me;
    }

    private Task owned(Long id) {
        Task t = tasks.findById(id).orElseThrow(Access::notFound);
        if (!t.getMentor().getId().equals(current.id())) throw Access.forbidden();
        return t;
    }

    private void apply(Task t, TaskRequest r) {
        t.setTitle(r.title().trim());
        t.setDescription(Access.clean(r.description()));
        t.setDueDate(r.dueDate());
        t.setPriority(r.priority() == null ? Task.Priority.MEDIUM : r.priority());
        if (r.goalId() != null) {
            Goal g = goals.findById(r.goalId()).orElseThrow(Access::notFound);
            if (!g.getMentee().getId().equals(t.getMentee().getId())) throw Access.bad("goal_mismatch");
            t.setGoal(g);
        } else {
            t.setGoal(null);
        }
    }
}

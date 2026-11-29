package com.outliers.web;

import com.outliers.model.Attachment;
import com.outliers.model.Goal;
import com.outliers.model.Submission;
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

import java.net.URI;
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

    public record StatusRequest(@NotNull Task.Status status) {}

    public record FileRef(@NotBlank @Size(max = 300) String url, @NotBlank @Size(max = 200) String name, long size,
                          @Size(max = 120) String contentType) {}

    public record SubmitRequest(@Size(max = 4000) String note,
                                @Size(max = 10) List<@NotBlank @Size(max = 1000) String> links,
                                @Size(max = 10) List<@Valid FileRef> files) {}

    public record ReviewRequest(boolean approved, @Size(max = 2000) String feedback) {}

    /** everyone = also remind the other mentees who received the same task and haven't finished it. */
    public record RemindRequest(@Size(max = 1000) String message, boolean everyone) {}

    public record RemindResult(int sent, List<Dtos.TaskDto> tasks) {}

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
     * Simple moves: the mentee starts a task (TODO / IN_PROGRESS); the mentor can also reopen or close it.
     * Submitting goes through /submit and approving through /review.
     */
    @PatchMapping("/{id}/status")
    public Dtos.TaskDto status(@PathVariable Long id, @Valid @RequestBody StatusRequest r) {
        User me = current.get();
        Task t = find(id);
        boolean isMentor = t.getMentor().getId().equals(me.getId());
        boolean isMentee = t.getMentee().getId().equals(me.getId());
        if (!isMentor && !isMentee) throw Access.forbidden();
        if (r.status() == Task.Status.SUBMITTED) throw Access.bad("bad_request");
        Task.Status prev = t.getStatus();
        if (!isMentor && (r.status() == Task.Status.DONE || prev == Task.Status.DONE)) throw Access.forbidden();

        t.setStatus(r.status());
        t.setCompletedAt(r.status() == Task.Status.DONE ? (prev == Task.Status.DONE ? t.getCompletedAt() : Instant.now()) : null);
        return dto(tasks.save(t));
    }

    /** Mentee sends work for review: a message, links and/or files (at least one of them). */
    @PostMapping("/{id}/submit")
    @Transactional
    public Dtos.TaskDto submit(@PathVariable Long id, @Valid @RequestBody SubmitRequest r) {
        User me = current.get();
        Task t = find(id);
        if (!t.getMentee().getId().equals(me.getId())) throw Access.forbidden();
        if (t.getStatus() == Task.Status.SUBMITTED || t.getStatus() == Task.Status.DONE) throw Access.bad("bad_request");

        String note = Access.clean(r.note());
        List<String> links = r.links() == null ? List.of()
                : r.links().stream().map(TaskController::normalizeLink).distinct().toList();
        List<FileRef> files = r.files() == null ? List.of()
                : r.files().stream().filter(f -> f.url().startsWith("/uploads/")).toList();
        if (note == null && links.isEmpty() && files.isEmpty()) throw Access.bad("empty_submission");

        Submission s = new Submission();
        s.setTask(t);
        s.setNote(note);
        s.getLinks().addAll(links);
        files.forEach(f -> s.getFiles().add(new Attachment(f.url(), f.name().trim(), Math.max(0, f.size()), f.contentType())));
        t.getSubmissions().add(s);
        t.setStatus(Task.Status.SUBMITTED);
        t.setCompletedAt(null);
        tasks.save(t);
        notifier.taskSubmitted(t, s);
        return dto(t);
    }

    /** Mentor-only: approve the latest submission or send it back with feedback. */
    @PostMapping("/{id}/review")
    @Transactional
    public Dtos.TaskDto review(@PathVariable Long id, @Valid @RequestBody ReviewRequest r) {
        Task t = owned(id);
        if (t.getStatus() != Task.Status.SUBMITTED) throw Access.bad("bad_request");
        String feedback = Access.clean(r.feedback());
        if (!t.getSubmissions().isEmpty()) {
            Submission latest = t.getSubmissions().get(t.getSubmissions().size() - 1);
            latest.setOutcome(r.approved() ? Submission.Outcome.APPROVED : Submission.Outcome.CHANGES_REQUESTED);
            latest.setFeedback(feedback);
            latest.setReviewedAt(Instant.now());
        }
        if (feedback != null) t.setFeedback(feedback);
        t.setStatus(r.approved() ? Task.Status.DONE : Task.Status.IN_PROGRESS);
        t.setCompletedAt(r.approved() ? Instant.now() : null);
        tasks.save(t);
        notifier.taskReviewed(t, r.approved(), feedback);
        return dto(t);
    }

    /**
     * Mentor-only: email a reminder (with an optional personal message) to this task's mentee,
     * or to every mentee who received the same task and hasn't finished it yet.
     */
    @PostMapping("/{id}/remind")
    @Transactional
    public RemindResult remind(@PathVariable Long id, @Valid @RequestBody RemindRequest r) {
        Task task = owned(id);
        List<Task> targets = r.everyone() && task.getBatchId() != null
                ? tasks.findByBatchId(task.getBatchId()).stream()
                        .filter(t -> t.getMentor().getId().equals(task.getMentor().getId()))
                        .toList()
                : List.of(task);
        List<Task> open = targets.stream().filter(t -> t.getStatus() != Task.Status.DONE).toList();
        if (open.isEmpty()) throw Access.bad("nothing_to_remind");

        Instant now = Instant.now();
        Instant cutoff = now.minus(5, ChronoUnit.MINUTES);
        List<Task> due = open.stream().filter(t -> t.getLastReminderAt() == null || t.getLastReminderAt().isBefore(cutoff)).toList();
        if (due.isEmpty()) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "too_soon");

        String message = Access.clean(r.message());
        for (Task t : due) {
            t.setLastReminderAt(now);
            notifier.taskReminder(t, message);
        }
        tasks.saveAll(due);
        return new RemindResult(due.size(), due.stream().map(this::dto).toList());
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        tasks.delete(owned(id));
    }

    static String normalizeLink(String raw) {
        String v = raw.trim();
        if (!v.matches("(?i)^https?://.*")) v = "https://" + v;
        try {
            if (URI.create(v).getHost() == null) throw Access.bad("bad_link");
        } catch (IllegalArgumentException e) {
            throw Access.bad("bad_link");
        }
        return v;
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

    private Task find(Long id) {
        return tasks.findById(id).orElseThrow(Access::notFound);
    }

    private Task owned(Long id) {
        Task t = find(id);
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

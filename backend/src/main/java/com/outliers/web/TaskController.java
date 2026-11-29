package com.outliers.web;

import com.outliers.handler.exception.BadRequestException;
import com.outliers.handler.exception.ForbiddenException;
import com.outliers.handler.exception.NotFoundException;
import com.outliers.handler.exception.TooManyRequestsException;
import com.outliers.model.Attachment;
import com.outliers.model.Goal;
import com.outliers.model.Submission;
import com.outliers.model.Task;
import com.outliers.model.User;
import com.outliers.repository.GoalRepository;
import com.outliers.repository.TaskRepository;
import com.outliers.repository.UserRepository;
import com.outliers.security.CurrentUser;
import com.outliers.service.Access;
import com.outliers.service.Notifier;
import com.outliers.util.enums.ErrorCode;
import com.outliers.util.enums.Role;
import com.outliers.util.enums.SubmissionOutcome;
import com.outliers.util.enums.TaskPriority;
import com.outliers.util.enums.TaskStatus;
import com.outliers.web.Inputs.FileRef;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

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
    public record TaskRequest(List<Long> menteeIds, @NotBlank @Size(max = 200) String title,
                              @Size(max = 4000) String description, LocalDate dueDate, TaskPriority priority,
                              Long goalId) {}

    public record StatusRequest(@NotNull TaskStatus status) {}

    public record SubmitRequest(@Size(max = 4000) String note,
                                @Size(max = 10) List<@NotBlank @Size(max = 1000) String> links,
                                @Size(max = 10) List<@Valid FileRef> files) {}

    public record ReviewRequest(boolean approved, @Size(max = 2000) String feedback) {}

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

    @GetMapping
    public List<Dtos.TaskDto> list(@RequestParam(required = false) Long menteeId) {
        User me = current.get();
        List<Task> list;
        if (me.getRole() == Role.MENTEE) list = tasks.findByMentee_IdOrderByCreatedAtDesc(me.getId());
        else if (menteeId != null) list = tasks.findByMentor_IdAndMentee_IdOrderByCreatedAtDesc(me.getId(), menteeId);
        else list = tasks.findByMentor_IdOrderByCreatedAtDesc(me.getId());
        Map<String, Long> groups = groupSizes(list);
        return list.stream().map(t -> Dtos.task(t, t.getBatchId() == null ? 1 : groups.getOrDefault(t.getBatchId(), 1L).intValue())).toList();
    }

    @PostMapping
    @Transactional
    public List<Dtos.TaskDto> create(@Valid @RequestBody TaskRequest r) {
        User me = mentor();
        List<Long> ids = r.menteeIds() == null ? List.of() : r.menteeIds().stream().filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) throw new BadRequestException(ErrorCode.MENTEE_REQUIRED);
        if (r.goalId() != null && ids.size() != 1) throw new BadRequestException(ErrorCode.GOAL_SINGLE_MENTEE);
        ids.forEach(id -> access.requireMentorOf(me.getId(), id));

        String batchId = ids.size() > 1 ? UUID.randomUUID().toString() : null;
        List<Task> created = new ArrayList<>();
        for (Long menteeId : ids) {
            Task t = new Task();
            t.setMentor(me);
            t.setMentee(users.findById(menteeId).orElseThrow(NotFoundException::new));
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

    @PatchMapping("/{id}/status")
    public Dtos.TaskDto status(@PathVariable Long id, @Valid @RequestBody StatusRequest r) {
        User me = current.get();
        Task t = find(id);
        boolean isMentor = t.getMentor().getId().equals(me.getId());
        boolean isMentee = t.getMentee().getId().equals(me.getId());
        if (!isMentor && !isMentee) throw new ForbiddenException();
        if (r.status() == TaskStatus.SUBMITTED) throw new BadRequestException();
        TaskStatus prev = t.getStatus();
        if (!isMentor && (r.status() == TaskStatus.DONE || prev == TaskStatus.DONE)) throw new ForbiddenException();

        t.setStatus(r.status());
        t.setCompletedAt(r.status() == TaskStatus.DONE ? (prev == TaskStatus.DONE ? t.getCompletedAt() : Instant.now()) : null);
        return dto(tasks.save(t));
    }

    @PostMapping("/{id}/submit")
    @Transactional
    public Dtos.TaskDto submit(@PathVariable Long id, @Valid @RequestBody SubmitRequest r) {
        User me = current.get();
        Task t = find(id);
        if (!t.getMentee().getId().equals(me.getId())) throw new ForbiddenException();
        if (t.getStatus() == TaskStatus.SUBMITTED || t.getStatus() == TaskStatus.DONE) throw new BadRequestException();

        String note = Access.clean(r.note());
        List<String> links = Inputs.links(r.links());
        List<Attachment> files = Inputs.files(r.files());
        if (note == null && links.isEmpty() && files.isEmpty()) throw new BadRequestException(ErrorCode.EMPTY_SUBMISSION);

        Submission s = new Submission();
        s.setTask(t);
        s.setNote(note);
        s.getLinks().addAll(links);
        s.getFiles().addAll(files);
        t.getSubmissions().add(s);
        t.setStatus(TaskStatus.SUBMITTED);
        t.setCompletedAt(null);
        tasks.save(t);
        notifier.taskSubmitted(t, s);
        return dto(t);
    }

    @PostMapping("/{id}/review")
    @Transactional
    public Dtos.TaskDto review(@PathVariable Long id, @Valid @RequestBody ReviewRequest r) {
        Task t = owned(id);
        if (t.getStatus() != TaskStatus.SUBMITTED) throw new BadRequestException();
        String feedback = Access.clean(r.feedback());
        if (!t.getSubmissions().isEmpty()) {
            Submission latest = t.getSubmissions().get(t.getSubmissions().size() - 1);
            latest.setOutcome(r.approved() ? SubmissionOutcome.APPROVED : SubmissionOutcome.CHANGES_REQUESTED);
            latest.setFeedback(feedback);
            latest.setReviewedAt(Instant.now());
        }
        if (feedback != null) t.setFeedback(feedback);
        t.setStatus(r.approved() ? TaskStatus.DONE : TaskStatus.IN_PROGRESS);
        t.setCompletedAt(r.approved() ? Instant.now() : null);
        tasks.save(t);
        notifier.taskReviewed(t, r.approved(), feedback);
        return dto(t);
    }

    @PostMapping("/{id}/remind")
    @Transactional
    public RemindResult remind(@PathVariable Long id, @Valid @RequestBody RemindRequest r) {
        Task task = owned(id);
        List<Task> targets = r.everyone() && task.getBatchId() != null
                ? tasks.findByBatchId(task.getBatchId()).stream()
                        .filter(t -> t.getMentor().getId().equals(task.getMentor().getId()))
                        .toList()
                : List.of(task);
        List<Task> open = targets.stream().filter(t -> t.getStatus() != TaskStatus.DONE).toList();
        if (open.isEmpty()) throw new BadRequestException(ErrorCode.NOTHING_TO_REMIND);

        Instant now = Instant.now();
        Instant cutoff = now.minus(5, ChronoUnit.MINUTES);
        List<Task> due = open.stream().filter(t -> t.getLastReminderAt() == null || t.getLastReminderAt().isBefore(cutoff)).toList();
        if (due.isEmpty()) throw new TooManyRequestsException(ErrorCode.TOO_SOON);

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
        if (me.getRole() != Role.MENTOR) throw new ForbiddenException();
        return me;
    }

    private Task find(Long id) {
        return tasks.findById(id).orElseThrow(NotFoundException::new);
    }

    private Task owned(Long id) {
        Task t = find(id);
        if (!t.getMentor().getId().equals(current.id())) throw new ForbiddenException();
        return t;
    }

    private void apply(Task t, TaskRequest r) {
        t.setTitle(r.title().trim());
        t.setDescription(Access.clean(r.description()));
        t.setDueDate(r.dueDate());
        t.setPriority(r.priority() == null ? TaskPriority.MEDIUM : r.priority());
        if (r.goalId() != null) {
            Goal g = goals.findById(r.goalId()).orElseThrow(NotFoundException::new);
            if (!g.getMentee().getId().equals(t.getMentee().getId())) throw new BadRequestException(ErrorCode.GOAL_MISMATCH);
            t.setGoal(g);
        } else {
            t.setGoal(null);
        }
    }
}

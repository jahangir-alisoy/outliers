package com.outliers.service;

import com.outliers.dto.request.ReminderRequest;
import com.outliers.dto.request.ReviewRequest;
import com.outliers.dto.request.SubmissionRequest;
import com.outliers.dto.request.TaskRequest;
import com.outliers.dto.request.TaskStatusRequest;
import com.outliers.dto.response.ReminderResponse;
import com.outliers.dto.response.TaskResponse;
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
import com.outliers.repository.projection.BatchCount;
import com.outliers.security.CurrentUser;
import com.outliers.util.TextUtils;
import com.outliers.util.enums.ErrorCode;
import com.outliers.util.enums.Role;
import com.outliers.util.enums.SubmissionOutcome;
import com.outliers.util.enums.TaskPriority;
import com.outliers.util.enums.TaskStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TaskService {
    private static final Duration REMINDER_COOLDOWN = Duration.ofMinutes(5);
    private static final int SINGLE = 1;

    private final CurrentUser currentUser;
    private final UserRepository userRepository;
    private final TaskRepository taskRepository;
    private final GoalRepository goalRepository;
    private final AccessService accessService;
    private final AttachmentService attachmentService;
    private final Notifier notifier;

    @Transactional(readOnly = true)
    public List<TaskResponse> list(Long menteeId) {
        User user = currentUser.get();
        List<Task> tasks;
        if (user.getRole() == Role.MENTEE) {
            tasks = taskRepository.findByMentee_IdOrderByCreatedAtDesc(user.getId());
        } else if (menteeId != null) {
            tasks = taskRepository.findByMentor_IdAndMentee_IdOrderByCreatedAtDesc(user.getId(), menteeId);
        } else {
            tasks = taskRepository.findByMentor_IdOrderByCreatedAtDesc(user.getId());
        }
        Map<String, Long> batchSizes = batchSizes(tasks);
        return tasks.stream()
                .map(task -> TaskResponse.from(task, task.getBatchId() == null
                        ? SINGLE : batchSizes.getOrDefault(task.getBatchId(), 1L).intValue()))
                .toList();
    }

    @Transactional
    public List<TaskResponse> create(TaskRequest request) {
        User mentor = currentUser.get();
        accessService.requireMentor(mentor);
        List<Long> menteeIds = request.menteeIds() == null ? List.of()
                : request.menteeIds().stream().filter(Objects::nonNull).distinct().toList();
        if (menteeIds.isEmpty()) {
            throw new BadRequestException(ErrorCode.MENTEE_REQUIRED);
        }
        if (request.goalId() != null && menteeIds.size() != SINGLE) {
            throw new BadRequestException(ErrorCode.GOAL_SINGLE_MENTEE);
        }
        menteeIds.forEach(menteeId -> accessService.requireMentorOf(mentor.getId(), menteeId));
        String batchId = menteeIds.size() > SINGLE ? UUID.randomUUID().toString() : null;
        List<Task> created = new ArrayList<>();
        for (Long menteeId : menteeIds) {
            Task task = Task.builder()
                    .mentor(mentor)
                    .mentee(userRepository.findById(menteeId).orElseThrow(NotFoundException::new))
                    .batchId(batchId)
                    .build();
            apply(task, request);
            created.add(taskRepository.save(task));
        }
        created.forEach(notifier::taskAssigned);
        return created.stream().map(task -> TaskResponse.from(task, created.size())).toList();
    }

    @Transactional
    public TaskResponse update(Long id, TaskRequest request) {
        Task task = ownedByMentor(id);
        apply(task, request);
        return response(taskRepository.save(task));
    }

    @Transactional
    public TaskResponse updateStatus(Long id, TaskStatusRequest request) {
        Long userId = currentUser.id();
        Task task = find(id);
        boolean mentor = task.isMentor(userId);
        if (!mentor && !task.isMentee(userId)) {
            throw new ForbiddenException();
        }
        if (request.status() == TaskStatus.SUBMITTED) {
            throw new BadRequestException();
        }
        TaskStatus previous = task.getStatus();
        if (!mentor && (request.status() == TaskStatus.DONE || previous == TaskStatus.DONE)) {
            throw new ForbiddenException();
        }
        task.setStatus(request.status());
        task.setCompletedAt(completedAt(task, previous, request.status()));
        return response(taskRepository.save(task));
    }

    @Transactional
    public TaskResponse submit(Long id, SubmissionRequest request) {
        Task task = find(id);
        if (!task.isMentee(currentUser.id())) {
            throw new ForbiddenException();
        }
        if (task.getStatus() == TaskStatus.SUBMITTED || task.getStatus() == TaskStatus.DONE) {
            throw new BadRequestException();
        }
        String note = TextUtils.clean(request.note());
        List<String> links = attachmentService.links(request.links());
        List<Attachment> files = attachmentService.files(request.files());
        if (note == null && links.isEmpty() && files.isEmpty()) {
            throw new BadRequestException(ErrorCode.EMPTY_SUBMISSION);
        }
        Submission submission = Submission.builder().task(task).note(note).build();
        submission.getLinks().addAll(links);
        submission.getFiles().addAll(files);
        task.getSubmissions().add(submission);
        task.setStatus(TaskStatus.SUBMITTED);
        task.setCompletedAt(null);
        taskRepository.save(task);
        notifier.taskSubmitted(task, submission);
        return response(task);
    }

    @Transactional
    public TaskResponse review(Long id, ReviewRequest request) {
        Task task = ownedByMentor(id);
        if (task.getStatus() != TaskStatus.SUBMITTED) {
            throw new BadRequestException();
        }
        String feedback = TextUtils.clean(request.feedback());
        if (!task.getSubmissions().isEmpty()) {
            Submission latest = task.getSubmissions().getLast();
            latest.setOutcome(request.approved() ? SubmissionOutcome.APPROVED : SubmissionOutcome.CHANGES_REQUESTED);
            latest.setFeedback(feedback);
            latest.setReviewedAt(Instant.now());
        }
        if (feedback != null) {
            task.setFeedback(feedback);
        }
        task.setStatus(request.approved() ? TaskStatus.DONE : TaskStatus.IN_PROGRESS);
        task.setCompletedAt(request.approved() ? Instant.now() : null);
        taskRepository.save(task);
        notifier.taskReviewed(task, request.approved(), feedback);
        return response(task);
    }

    @Transactional
    public ReminderResponse remind(Long id, ReminderRequest request) {
        Task task = ownedByMentor(id);
        List<Task> targets = request.everyone() && task.getBatchId() != null
                ? taskRepository.findByBatchId(task.getBatchId()).stream()
                        .filter(candidate -> candidate.isMentor(task.getMentor().getId()))
                        .toList()
                : List.of(task);
        List<Task> open = targets.stream().filter(target -> target.getStatus() != TaskStatus.DONE).toList();
        if (open.isEmpty()) {
            throw new BadRequestException(ErrorCode.NOTHING_TO_REMIND);
        }
        Instant now = Instant.now();
        Instant cutoff = now.minus(REMINDER_COOLDOWN);
        List<Task> due = open.stream()
                .filter(target -> target.getLastReminderAt() == null || target.getLastReminderAt().isBefore(cutoff))
                .toList();
        if (due.isEmpty()) {
            throw new TooManyRequestsException(ErrorCode.TOO_SOON);
        }
        String message = TextUtils.clean(request.message());
        due.forEach(target -> {
            target.setLastReminderAt(now);
            notifier.taskReminder(target, message);
        });
        taskRepository.saveAll(due);
        return new ReminderResponse(due.size(), due.stream().map(this::response).toList());
    }

    @Transactional
    public void delete(Long id) {
        taskRepository.delete(ownedByMentor(id));
    }

    private TaskResponse response(Task task) {
        int batchSize = task.getBatchId() == null ? SINGLE : (int) taskRepository.countByBatchId(task.getBatchId());
        return TaskResponse.from(task, batchSize);
    }

    private Map<String, Long> batchSizes(List<Task> tasks) {
        Set<String> batchIds = tasks.stream().map(Task::getBatchId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (batchIds.isEmpty()) {
            return Map.of();
        }
        return taskRepository.countByBatchIds(batchIds).stream()
                .collect(Collectors.toMap(BatchCount::batchId, BatchCount::count));
    }

    private Task find(Long id) {
        return taskRepository.findById(id).orElseThrow(NotFoundException::new);
    }

    private Task ownedByMentor(Long id) {
        Task task = find(id);
        if (!task.isMentor(currentUser.id())) {
            throw new ForbiddenException();
        }
        return task;
    }

    private void apply(Task task, TaskRequest request) {
        task.setTitle(request.title().strip());
        task.setDescription(TextUtils.clean(request.description()));
        task.setDueDate(request.dueDate());
        task.setPriority(request.priority() == null ? TaskPriority.MEDIUM : request.priority());
        task.setGoal(request.goalId() == null ? null : goalOf(task, request.goalId()));
    }

    private Goal goalOf(Task task, Long goalId) {
        Goal goal = goalRepository.findById(goalId).orElseThrow(NotFoundException::new);
        if (!goal.getMentee().getId().equals(task.getMentee().getId())) {
            throw new BadRequestException(ErrorCode.GOAL_MISMATCH);
        }
        return goal;
    }

    private static Instant completedAt(Task task, TaskStatus previous, TaskStatus next) {
        if (next != TaskStatus.DONE) {
            return null;
        }
        return previous == TaskStatus.DONE ? task.getCompletedAt() : Instant.now();
    }
}

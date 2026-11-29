package com.outliers.service;

import com.outliers.dto.request.GoalRequest;
import com.outliers.dto.request.GoalStatusRequest;
import com.outliers.dto.response.GoalResponse;
import com.outliers.handler.exception.BadRequestException;
import com.outliers.handler.exception.NotFoundException;
import com.outliers.model.Goal;
import com.outliers.model.Task;
import com.outliers.model.User;
import com.outliers.repository.GoalRepository;
import com.outliers.repository.TaskRepository;
import com.outliers.repository.UserRepository;
import com.outliers.security.CurrentUser;
import com.outliers.util.TextUtils;
import com.outliers.util.enums.ErrorCode;
import com.outliers.util.enums.GoalStatus;
import com.outliers.util.enums.PostKind;
import com.outliers.util.enums.Role;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class GoalService {
    private final CurrentUser currentUser;
    private final UserRepository userRepository;
    private final GoalRepository goalRepository;
    private final TaskRepository taskRepository;
    private final AccessService accessService;
    private final MilestoneService milestoneService;

    @Transactional(readOnly = true)
    public List<GoalResponse> list(Long menteeId) {
        User viewer = currentUser.get();
        Long ownerId = menteeId != null ? menteeId : viewer.getId();
        accessService.requireTrackAccess(viewer, ownerId);
        Map<Long, List<Task>> tasksByGoal = tasksByGoal(taskRepository.findByMentee_IdOrderByCreatedAtDesc(ownerId));
        return goalRepository.findByMentee_IdOrderByCreatedAtDesc(ownerId).stream()
                .map(goal -> GoalResponse.from(goal, tasksByGoal.getOrDefault(goal.getId(), List.of())))
                .toList();
    }

    @Transactional
    public GoalResponse create(GoalRequest request) {
        User creator = currentUser.get();
        Long menteeId = creator.getRole() == Role.MENTEE ? creator.getId() : request.menteeId();
        if (menteeId == null) {
            throw new BadRequestException(ErrorCode.MENTEE_REQUIRED);
        }
        accessService.requireTrackAccess(creator, menteeId);
        User mentee = creator.getId().equals(menteeId)
                ? creator : userRepository.findById(menteeId).orElseThrow(NotFoundException::new);
        Goal goal = Goal.builder().mentee(mentee).createdBy(creator).build();
        apply(goal, request);
        return GoalResponse.from(goalRepository.save(goal), List.of());
    }

    @Transactional
    public GoalResponse update(Long id, GoalRequest request) {
        Goal goal = editable(id);
        apply(goal, request);
        goalRepository.save(goal);
        milestoneService.rename(PostKind.GOAL, goal.getId(), goal.getTitle());
        return GoalResponse.from(goal, taskRepository.findByGoal_Id(id));
    }

    @Transactional
    public GoalResponse updateStatus(Long id, GoalStatusRequest request) {
        Goal goal = editable(id);
        boolean achieved = request.status() == GoalStatus.ACHIEVED;
        goal.setStatus(request.status());
        goal.setAchievedAt(achieved ? Instant.now() : null);
        goalRepository.save(goal);
        if (achieved) {
            milestoneService.goalAchieved(goal);
        } else {
            milestoneService.remove(PostKind.GOAL, goal.getId());
        }
        return GoalResponse.from(goal, taskRepository.findByGoal_Id(id));
    }

    @Transactional
    public void delete(Long id) {
        Goal goal = editable(id);
        List<Task> linked = taskRepository.findByGoal_Id(id);
        linked.forEach(task -> task.setGoal(null));
        taskRepository.saveAll(linked);
        milestoneService.remove(PostKind.GOAL, goal.getId());
        goalRepository.delete(goal);
    }

    private Goal editable(Long id) {
        Goal goal = goalRepository.findById(id).orElseThrow(NotFoundException::new);
        accessService.requireTrackAccess(currentUser.get(), goal.getMentee().getId());
        return goal;
    }

    private static void apply(Goal goal, GoalRequest request) {
        goal.setTitle(request.title().strip());
        goal.setDescription(TextUtils.clean(request.description()));
        goal.setTargetDate(request.targetDate());
    }

    static Map<Long, List<Task>> tasksByGoal(List<Task> tasks) {
        return tasks.stream()
                .filter(task -> task.getGoal() != null)
                .collect(Collectors.groupingBy(task -> task.getGoal().getId()));
    }
}

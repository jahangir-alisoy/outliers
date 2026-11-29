package com.outliers.web;

import com.outliers.handler.exception.BadRequestException;
import com.outliers.handler.exception.NotFoundException;
import com.outliers.model.Goal;
import com.outliers.model.Task;
import com.outliers.model.User;
import com.outliers.repository.GoalRepository;
import com.outliers.repository.TaskRepository;
import com.outliers.repository.UserRepository;
import com.outliers.security.CurrentUser;
import com.outliers.service.Access;
import com.outliers.service.MilestoneService;
import com.outliers.util.enums.ErrorCode;
import com.outliers.util.enums.GoalStatus;
import com.outliers.util.enums.PostKind;
import com.outliers.util.enums.Role;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/goals")
public class GoalController {
    public record GoalRequest(Long menteeId, @NotBlank @Size(max = 200) String title, @Size(max = 2000) String description,
                              LocalDate targetDate) {}

    public record StatusRequest(@NotNull GoalStatus status) {}

    private final CurrentUser current;
    private final UserRepository users;
    private final GoalRepository goals;
    private final TaskRepository tasks;
    private final Access access;
    private final MilestoneService milestones;

    public GoalController(CurrentUser current, UserRepository users, GoalRepository goals, TaskRepository tasks,
                          Access access, MilestoneService milestones) {
        this.current = current;
        this.users = users;
        this.goals = goals;
        this.tasks = tasks;
        this.access = access;
        this.milestones = milestones;
    }

    @GetMapping
    public List<Dtos.GoalDto> list(@RequestParam(required = false) Long menteeId) {
        User me = current.get();
        Long id = menteeId != null ? menteeId : me.getId();
        access.requireTrackAccess(me, id);
        Map<Long, List<Task>> byGoal = tasks.findByMentee_IdOrderByCreatedAtDesc(id).stream()
                .filter(t -> t.getGoal() != null)
                .collect(Collectors.groupingBy(t -> t.getGoal().getId()));
        return goals.findByMentee_IdOrderByCreatedAtDesc(id).stream()
                .map(g -> Dtos.goal(g, byGoal.getOrDefault(g.getId(), List.of())))
                .toList();
    }

    @PostMapping
    public Dtos.GoalDto create(@Valid @RequestBody GoalRequest r) {
        User me = current.get();
        Long menteeId = me.getRole() == Role.MENTEE ? me.getId() : r.menteeId();
        if (menteeId == null) throw new BadRequestException(ErrorCode.MENTEE_REQUIRED);
        access.requireTrackAccess(me, menteeId);
        Goal g = new Goal();
        g.setMentee(me.getId().equals(menteeId) ? me : users.findById(menteeId).orElseThrow(NotFoundException::new));
        g.setCreatedBy(me);
        apply(g, r);
        return Dtos.goal(goals.save(g), List.of());
    }

    @PutMapping("/{id}")
    @Transactional
    public Dtos.GoalDto update(@PathVariable Long id, @Valid @RequestBody GoalRequest r) {
        Goal g = editable(id);
        apply(g, r);
        goals.save(g);
        milestones.rename(PostKind.GOAL, g.getId(), g.getTitle());
        return Dtos.goal(g, tasks.findByGoal_Id(id));
    }

    @PatchMapping("/{id}/status")
    @Transactional
    public Dtos.GoalDto status(@PathVariable Long id, @Valid @RequestBody StatusRequest r) {
        Goal g = editable(id);
        g.setStatus(r.status());
        g.setAchievedAt(r.status() == GoalStatus.ACHIEVED ? Instant.now() : null);
        goals.save(g);
        if (r.status() == GoalStatus.ACHIEVED) milestones.goalAchieved(g);
        else milestones.remove(PostKind.GOAL, g.getId());
        return Dtos.goal(g, tasks.findByGoal_Id(id));
    }

    @DeleteMapping("/{id}")
    @Transactional
    public void delete(@PathVariable Long id) {
        Goal g = editable(id);
        List<Task> linked = tasks.findByGoal_Id(id);
        linked.forEach(t -> t.setGoal(null));
        tasks.saveAll(linked);
        milestones.remove(PostKind.GOAL, g.getId());
        goals.delete(g);
    }

    private Goal editable(Long id) {
        Goal g = goals.findById(id).orElseThrow(NotFoundException::new);
        access.requireTrackAccess(current.get(), g.getMentee().getId());
        return g;
    }

    private static void apply(Goal g, GoalRequest r) {
        g.setTitle(r.title().trim());
        g.setDescription(Access.clean(r.description()));
        g.setTargetDate(r.targetDate());
    }
}

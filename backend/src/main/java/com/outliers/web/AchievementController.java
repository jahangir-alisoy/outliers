package com.outliers.web;

import com.outliers.handler.exception.ForbiddenException;
import com.outliers.handler.exception.NotFoundException;
import com.outliers.model.Achievement;
import com.outliers.model.User;
import com.outliers.repository.AchievementRepository;
import com.outliers.repository.UserRepository;
import com.outliers.security.CurrentUser;
import com.outliers.service.Access;
import com.outliers.service.MilestoneService;
import com.outliers.service.Notifier;
import com.outliers.util.enums.PostKind;
import com.outliers.util.enums.Role;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/achievements")
public class AchievementController {
    public static final Set<String> ICONS =
            Set.of("trophy", "star", "rocket", "target", "flame", "medal", "zap", "crown", "award", "gem");

    public record AwardRequest(@NotNull Long menteeId, @NotBlank @Size(max = 120) String title,
                               @Size(max = 1000) String description, String icon) {}

    private final CurrentUser current;
    private final UserRepository users;
    private final AchievementRepository achievements;
    private final Access access;
    private final Notifier notifier;
    private final MilestoneService milestones;

    public AchievementController(CurrentUser current, UserRepository users, AchievementRepository achievements,
                                 Access access, Notifier notifier, MilestoneService milestones) {
        this.current = current;
        this.users = users;
        this.achievements = achievements;
        this.access = access;
        this.notifier = notifier;
        this.milestones = milestones;
    }

    @GetMapping
    public List<Dtos.AchievementDto> list(@RequestParam(required = false) Long menteeId) {
        User me = current.get();
        Long id = menteeId != null ? menteeId : me.getId();
        access.requireTrackAccess(me, id);
        return achievements.findByMentee_IdOrderByCreatedAtDesc(id).stream().map(Dtos::achievement).toList();
    }

    @PostMapping
    @Transactional
    public Dtos.AchievementDto award(@Valid @RequestBody AwardRequest r) {
        User me = current.get();
        if (me.getRole() != Role.MENTOR) throw new ForbiddenException();
        access.requireMentorOf(me.getId(), r.menteeId());
        Achievement a = new Achievement();
        a.setMentee(users.findById(r.menteeId()).orElseThrow(NotFoundException::new));
        a.setMentor(me);
        a.setTitle(r.title().trim());
        a.setDescription(Access.clean(r.description()));
        a.setIcon(r.icon() != null && ICONS.contains(r.icon()) ? r.icon() : "trophy");
        achievements.save(a);
        milestones.achievementAwarded(a);
        notifier.achievement(a);
        return Dtos.achievement(a);
    }

    @DeleteMapping("/{id}")
    @Transactional
    public void delete(@PathVariable Long id) {
        Achievement a = achievements.findById(id).orElseThrow(NotFoundException::new);
        if (!a.getMentor().getId().equals(current.id())) throw new ForbiddenException();
        milestones.remove(PostKind.ACHIEVEMENT, a.getId());
        achievements.delete(a);
    }
}

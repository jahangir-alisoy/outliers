package com.outliers.web;

import com.outliers.model.Achievement;
import com.outliers.model.User;
import com.outliers.repo.AchievementRepository;
import com.outliers.repo.UserRepository;
import com.outliers.security.CurrentUser;
import com.outliers.service.Access;
import com.outliers.service.Notifier;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;

/** Achievements are mentor-only: a mentor awards them to a connected mentee. */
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

    public AchievementController(CurrentUser current, UserRepository users, AchievementRepository achievements,
                                 Access access, Notifier notifier) {
        this.current = current;
        this.users = users;
        this.achievements = achievements;
        this.access = access;
        this.notifier = notifier;
    }

    @GetMapping
    public List<Dtos.AchievementDto> list(@RequestParam(required = false) Long menteeId) {
        User me = current.get();
        Long id = menteeId != null ? menteeId : me.getId();
        access.requireTrackAccess(me, id);
        return achievements.findByMentee_IdOrderByCreatedAtDesc(id).stream().map(Dtos::achievement).toList();
    }

    @PostMapping
    public Dtos.AchievementDto award(@Valid @RequestBody AwardRequest r) {
        User me = current.get();
        if (me.getRole() != User.Role.MENTOR) throw Access.forbidden();
        access.requireMentorOf(me.getId(), r.menteeId());
        Achievement a = new Achievement();
        a.setMentee(users.findById(r.menteeId()).orElseThrow(Access::notFound));
        a.setMentor(me);
        a.setTitle(r.title().trim());
        a.setDescription(Access.clean(r.description()));
        a.setIcon(r.icon() != null && ICONS.contains(r.icon()) ? r.icon() : "trophy");
        achievements.save(a);
        notifier.achievement(a);
        return Dtos.achievement(a);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        Achievement a = achievements.findById(id).orElseThrow(Access::notFound);
        if (!a.getMentor().getId().equals(current.id())) throw Access.forbidden();
        achievements.delete(a);
    }
}

package com.outliers.service;

import com.outliers.dto.request.AchievementRequest;
import com.outliers.dto.response.AchievementResponse;
import com.outliers.handler.exception.ForbiddenException;
import com.outliers.handler.exception.NotFoundException;
import com.outliers.model.Achievement;
import com.outliers.model.User;
import com.outliers.repository.AchievementRepository;
import com.outliers.repository.UserRepository;
import com.outliers.security.CurrentUser;
import com.outliers.util.TextUtils;
import com.outliers.util.enums.AchievementIcon;
import com.outliers.util.enums.PostKind;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AchievementService {
    private final CurrentUser currentUser;
    private final UserRepository userRepository;
    private final AchievementRepository achievementRepository;
    private final AccessService accessService;
    private final MilestoneService milestoneService;
    private final Notifier notifier;

    @Transactional
    public AchievementResponse award(AchievementRequest request) {
        User mentor = currentUser.get();
        accessService.requireMentor(mentor);
        accessService.requireMentorOf(mentor.getId(), request.menteeId());
        User mentee = userRepository.findById(request.menteeId()).orElseThrow(NotFoundException::new);
        return AchievementResponse.from(grant(mentor, mentee, request.title().strip(),
                TextUtils.clean(request.description()), request.icon()));
    }

    @Transactional
    public Achievement grant(User mentor, User mentee, String title, String description, String icon) {
        Achievement achievement = achievementRepository.save(Achievement.builder()
                .mentee(mentee)
                .mentor(mentor)
                .title(title)
                .description(description)
                .icon(AchievementIcon.keyOrDefault(icon))
                .build());
        milestoneService.achievementAwarded(achievement);
        notifier.achievement(achievement);
        return achievement;
    }

    @Transactional
    public void delete(Long id) {
        Achievement achievement = achievementRepository.findById(id).orElseThrow(NotFoundException::new);
        if (!achievement.getMentor().getId().equals(currentUser.id())) {
            throw new ForbiddenException();
        }
        milestoneService.remove(PostKind.ACHIEVEMENT, achievement.getId());
        achievementRepository.delete(achievement);
    }
}

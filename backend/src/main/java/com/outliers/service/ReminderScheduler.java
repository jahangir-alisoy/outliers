package com.outliers.service;

import com.outliers.config.AppProperties;
import com.outliers.dto.response.LeaderboardEntryResponse;
import com.outliers.model.Event;
import com.outliers.model.EventParticipant;
import com.outliers.model.Task;
import com.outliers.model.User;
import com.outliers.repository.EventRepository;
import com.outliers.repository.TaskRepository;
import com.outliers.util.enums.StepKind;
import com.outliers.util.enums.TaskStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class ReminderScheduler {
    private static final int DAYS_AHEAD = 2;

    private final TaskRepository taskRepository;
    private final EventRepository eventRepository;
    private final LeaderboardService leaderboardService;
    private final Notifier notifier;
    private final AppProperties properties;

    @Scheduled(cron = "${app.reminder-cron}", zone = "${app.reminder-zone}")
    @Transactional(readOnly = true)
    public void sendDailyReminders() {
        LocalDate today = LocalDate.now(properties.zone());
        Map<User, List<Task>> dueByMentee = taskRepository
                .findByStatusInAndDueDateLessThanEqual(TaskStatus.open(), today.plusDays(DAYS_AHEAD)).stream()
                .collect(Collectors.groupingBy(Task::getMentee, LinkedHashMap::new, Collectors.toList()));
        dueByMentee.forEach((mentee, tasks) -> {
            if (mentee.isEmailReminders()) {
                notifier.digest(mentee, tasks, today);
            }
        });
        Map<User, Long> reviewByMentor = taskRepository.findByStatus(TaskStatus.SUBMITTED).stream()
                .collect(Collectors.groupingBy(Task::getMentor, LinkedHashMap::new, Collectors.counting()));
        reviewByMentor.forEach((mentor, count) -> {
            if (mentor.isEmailReminders()) {
                notifier.reviewDigest(mentor, count);
            }
        });
        int eventDigests = sendEventDigests(today);
        log.info("Daily reminders: {} mentee digests, {} mentor review notes, {} event digests",
                dueByMentee.size(), reviewByMentor.size(), eventDigests);
    }

    private int sendEventDigests(LocalDate today) {
        Map<User, Map<Event, LeaderboardEntryResponse>> byParticipant = new LinkedHashMap<>();
        for (Event event : eventRepository.findActiveWithReminders(today)) {
            boolean daily = event.getSteps().stream().anyMatch(step -> step.getKind() == StepKind.DAILY);
            Map<Long, User> participants = event.getParticipants().stream()
                    .map(EventParticipant::getUser)
                    .collect(Collectors.toMap(User::getId, Function.identity()));
            leaderboardService.rank(event, today).stream()
                    .filter(entry -> !entry.activeToday() && (daily || !entry.completed()))
                    .forEach(entry -> byParticipant
                            .computeIfAbsent(participants.get(entry.user().id()), _ -> new LinkedHashMap<>())
                            .put(event, entry));
        }
        byParticipant.forEach((participant, items) -> {
            if (participant.isEmailReminders()) {
                notifier.eventDigest(participant, items);
            }
        });
        return byParticipant.size();
    }
}

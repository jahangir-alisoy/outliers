package com.outliers.service;

import com.outliers.config.AppProperties;
import com.outliers.model.Task;
import com.outliers.model.User;
import com.outliers.repository.TaskRepository;
import com.outliers.util.enums.TaskStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class ReminderScheduler {
    private static final int DAYS_AHEAD = 2;

    private final TaskRepository taskRepository;
    private final Notifier notifier;
    private final AppProperties properties;

    @Scheduled(cron = "${app.reminder-cron}", zone = "${app.reminder-zone}")
    @Transactional(readOnly = true)
    public void sendDailyReminders() {
        LocalDate today = LocalDate.now(ZoneId.of(properties.reminderZone()));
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
        log.info("Daily reminders: {} mentee digests, {} mentor review notes", dueByMentee.size(), reviewByMentor.size());
    }
}

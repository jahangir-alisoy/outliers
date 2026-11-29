package com.outliers.service;

import com.outliers.model.Task;
import com.outliers.model.User;
import com.outliers.repo.TaskRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Daily email reminders:
 *  - mentees get a digest of open tasks that are overdue or due within 2 days
 *  - mentors get a note about submissions waiting for their review
 */
@Component
public class ReminderScheduler {
    private static final Logger log = LoggerFactory.getLogger(ReminderScheduler.class);

    private final TaskRepository tasks;
    private final Notifier notifier;
    private final ZoneId zone;

    public ReminderScheduler(TaskRepository tasks, Notifier notifier, @Value("${app.reminder-zone}") String zone) {
        this.tasks = tasks;
        this.notifier = notifier;
        this.zone = ZoneId.of(zone);
    }

    @Scheduled(cron = "${app.reminder-cron}", zone = "${app.reminder-zone}")
    @Transactional(readOnly = true)
    public void daily() {
        LocalDate today = LocalDate.now(zone);

        Map<Long, User> mentees = new LinkedHashMap<>();
        Map<Long, List<Task>> due = new LinkedHashMap<>();
        for (Task t : tasks.findByStatusInAndDueDateLessThanEqual(List.of(Task.Status.TODO, Task.Status.IN_PROGRESS), today.plusDays(2))) {
            mentees.putIfAbsent(t.getMentee().getId(), t.getMentee());
            due.computeIfAbsent(t.getMentee().getId(), k -> new ArrayList<>()).add(t);
        }
        due.forEach((id, list) -> {
            User u = mentees.get(id);
            if (u.isEmailReminders()) notifier.digest(u, list, today);
        });

        Map<Long, User> mentors = new LinkedHashMap<>();
        Map<Long, Long> review = new LinkedHashMap<>();
        for (Task t : tasks.findByStatus(Task.Status.SUBMITTED)) {
            mentors.putIfAbsent(t.getMentor().getId(), t.getMentor());
            review.merge(t.getMentor().getId(), 1L, Long::sum);
        }
        review.forEach((id, count) -> {
            User u = mentors.get(id);
            if (u.isEmailReminders()) notifier.reviewDigest(u, count);
        });

        log.info("Daily reminders: {} mentee digests, {} mentor review notes", due.size(), review.size());
    }
}

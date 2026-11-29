package com.outliers.service;

import com.outliers.dto.response.LeaderboardEntryResponse;
import com.outliers.dto.response.UserSummaryResponse;
import com.outliers.model.Event;
import com.outliers.model.EventParticipant;
import com.outliers.model.EventStep;
import com.outliers.model.StepCompletion;
import com.outliers.model.User;
import com.outliers.repository.EventUpdateRepository;
import com.outliers.repository.StepCompletionRepository;
import com.outliers.repository.projection.UserDay;
import com.outliers.util.enums.StepKind;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.NavigableSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class LeaderboardService {
    public static final int UPDATE_XP = 10;
    private static final Comparator<LeaderboardEntryResponse> ORDER = Comparator
            .comparingInt(LeaderboardEntryResponse::xp).reversed()
            .thenComparing(Comparator.comparingInt(LeaderboardEntryResponse::streak).reversed())
            .thenComparing(entry -> entry.user().firstName(), String.CASE_INSENSITIVE_ORDER);

    private final StepCompletionRepository completionRepository;
    private final EventUpdateRepository updateRepository;

    @Transactional(readOnly = true)
    public List<LeaderboardEntryResponse> rank(Event event, LocalDate today) {
        Map<Long, List<StepCompletion>> completions = completionRepository.findByEventId(event.getId()).stream()
                .collect(Collectors.groupingBy(completion -> completion.getUser().getId()));
        Map<Long, Set<LocalDate>> postingDays = updateRepository.findPostingDays(event.getId()).stream()
                .filter(day -> withinEvent(event, day.day(), today))
                .collect(Collectors.groupingBy(UserDay::userId, Collectors.mapping(UserDay::day, Collectors.toSet())));
        int total = (int) event.getSteps().stream().filter(step -> step.getKind() == StepKind.ONCE).count();
        List<LeaderboardEntryResponse> sorted = event.getParticipants().stream()
                .map(EventParticipant::getUser)
                .map(user -> entry(user, completions.getOrDefault(user.getId(), List.of()),
                        postingDays.getOrDefault(user.getId(), Set.of()), total, today))
                .sorted(ORDER)
                .toList();
        List<LeaderboardEntryResponse> ranked = new ArrayList<>();
        int rank = 0;
        for (int index = 0; index < sorted.size(); index++) {
            LeaderboardEntryResponse entry = sorted.get(index);
            if (index == 0 || entry.xp() != sorted.get(index - 1).xp()) {
                rank = index + 1;
            }
            ranked.add(entry.toBuilder().rank(rank).build());
        }
        return ranked;
    }

    private static LeaderboardEntryResponse entry(User user, List<StepCompletion> completions,
                                                  Set<LocalDate> postingDays, int total, LocalDate today) {
        NavigableSet<LocalDate> days = new TreeSet<>(postingDays);
        Map<Long, Integer> counts = new HashMap<>();
        Set<Long> doneOnce = new HashSet<>();
        List<Long> doneToday = new ArrayList<>();
        int xp = postingDays.size() * UPDATE_XP;
        for (StepCompletion completion : completions) {
            EventStep step = completion.getStep();
            xp += step.getXp();
            days.add(completion.getCompletedOn());
            counts.merge(step.getId(), 1, Integer::sum);
            if (step.getKind() == StepKind.ONCE) {
                doneOnce.add(step.getId());
            }
            if (completion.getCompletedOn().equals(today)) {
                doneToday.add(step.getId());
            }
        }
        return LeaderboardEntryResponse.builder()
                .user(UserSummaryResponse.from(user))
                .xp(xp)
                .streak(streak(days, today))
                .bestStreak(bestStreak(days))
                .done(doneOnce.size())
                .total(total)
                .completed(total > 0 && doneOnce.size() >= total)
                .activeToday(days.contains(today))
                .postedToday(postingDays.contains(today))
                .lastActiveOn(days.isEmpty() ? null : days.last())
                .completions(counts)
                .doneToday(doneToday)
                .build();
    }

    private static int streak(NavigableSet<LocalDate> days, LocalDate today) {
        LocalDate cursor = days.contains(today) ? today : today.minusDays(1);
        int streak = 0;
        while (days.contains(cursor)) {
            streak++;
            cursor = cursor.minusDays(1);
        }
        return streak;
    }

    private static int bestStreak(NavigableSet<LocalDate> days) {
        int best = 0;
        int run = 0;
        LocalDate previous = null;
        for (LocalDate day : days) {
            run = previous != null && previous.plusDays(1).equals(day) ? run + 1 : 1;
            best = Math.max(best, run);
            previous = day;
        }
        return best;
    }

    private static boolean withinEvent(Event event, LocalDate day, LocalDate today) {
        return !day.isBefore(event.getStartDate()) && !day.isAfter(today)
                && (event.getEndDate() == null || !day.isAfter(event.getEndDate()));
    }
}

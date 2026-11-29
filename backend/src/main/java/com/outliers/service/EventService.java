package com.outliers.service;

import com.outliers.config.AppProperties;
import com.outliers.dto.request.EventParticipantsRequest;
import com.outliers.dto.request.EventReminderRequest;
import com.outliers.dto.request.EventRequest;
import com.outliers.dto.request.EventStepRequest;
import com.outliers.dto.response.EventReminderResponse;
import com.outliers.dto.response.EventResponse;
import com.outliers.dto.response.EventSummaryResponse;
import com.outliers.dto.response.LeaderboardEntryResponse;
import com.outliers.dto.response.StepResponse;
import com.outliers.dto.response.UserSummaryResponse;
import com.outliers.handler.exception.BadRequestException;
import com.outliers.handler.exception.ForbiddenException;
import com.outliers.handler.exception.NotFoundException;
import com.outliers.handler.exception.TooManyRequestsException;
import com.outliers.model.Event;
import com.outliers.model.EventParticipant;
import com.outliers.model.EventStep;
import com.outliers.model.StepCompletion;
import com.outliers.model.User;
import com.outliers.repository.EventRepository;
import com.outliers.repository.EventUpdateRepository;
import com.outliers.repository.StepCompletionRepository;
import com.outliers.repository.UserRepository;
import com.outliers.security.CurrentUser;
import com.outliers.util.TextUtils;
import com.outliers.util.enums.AchievementIcon;
import com.outliers.util.enums.ErrorCode;
import com.outliers.util.enums.EventStatus;
import com.outliers.util.enums.Role;
import com.outliers.util.enums.StepKind;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class EventService {
    private static final Duration REMINDER_COOLDOWN = Duration.ofMinutes(5);
    private static final int PREVIEW_SIZE = 5;
    private static final float PERCENT = 100f;

    private final CurrentUser currentUser;
    private final UserRepository userRepository;
    private final EventRepository eventRepository;
    private final StepCompletionRepository completionRepository;
    private final EventUpdateRepository updateRepository;
    private final AccessService accessService;
    private final LeaderboardService leaderboardService;
    private final AchievementService achievementService;
    private final Notifier notifier;
    private final AppProperties properties;

    @Transactional(readOnly = true)
    public List<EventSummaryResponse> list() {
        User user = currentUser.get();
        LocalDate today = today();
        List<User> connections = accessService.connections(user.getId());
        Set<Long> userIds = new HashSet<>();
        userIds.add(user.getId());
        if (user.getRole() == Role.MENTOR) {
            connections.stream()
                    .filter(connection -> connection.getRole() == Role.MENTEE)
                    .forEach(mentee -> userIds.add(mentee.getId()));
        }
        Map<Long, Event> events = new LinkedHashMap<>();
        eventRepository.findInvolving(userIds).forEach(event -> events.put(event.getId(), event));
        if (user.getRole() == Role.MENTEE && !connections.isEmpty()) {
            List<Long> ownerIds = connections.stream().map(User::getId).toList();
            eventRepository.findOpen(ownerIds, today).forEach(event -> events.putIfAbsent(event.getId(), event));
        }
        return events.values().stream()
                .map(event -> summary(event, user, today))
                .toList();
    }

    @Transactional(readOnly = true)
    public EventResponse get(Long id) {
        User user = currentUser.get();
        Event event = find(id);
        if (!accessService.canView(event, user)) {
            throw new ForbiddenException();
        }
        return response(event, user, today());
    }

    @Transactional
    public EventResponse create(EventRequest request) {
        User owner = currentUser.get();
        Event event = Event.builder().owner(owner).build();
        apply(event, request);
        List<User> added = syncParticipants(event, request.participantIds(), owner);
        syncSteps(event, request.steps());
        eventRepository.save(event);
        return saved(event, owner, added);
    }

    @Transactional
    public EventResponse update(Long id, EventRequest request) {
        User editor = currentUser.get();
        Event event = managed(id, editor);
        apply(event, request);
        List<User> added = syncParticipants(event, request.participantIds(), editor);
        syncSteps(event, request.steps());
        eventRepository.flush();
        return saved(event, editor, added);
    }

    @Transactional
    public EventResponse join(Long id) {
        User user = currentUser.get();
        Event event = find(id);
        LocalDate today = today();
        if (!accessService.mayJoin(event, user)) {
            throw new ForbiddenException();
        }
        if (event.status(today) == EventStatus.ENDED) {
            throw new BadRequestException(ErrorCode.EVENT_NOT_ACTIVE);
        }
        event.getParticipants().add(EventParticipant.builder().event(event).user(user).build());
        eventRepository.flush();
        return response(event, user, today);
    }

    @Transactional
    public EventResponse addParticipants(Long id, EventParticipantsRequest request) {
        User editor = currentUser.get();
        Event event = managed(id, editor);
        List<User> added = add(event, request.userIds(), editor);
        eventRepository.flush();
        return saved(event, editor, added);
    }

    @Transactional
    public void removeParticipant(Long id, Long userId) {
        User user = currentUser.get();
        Event event = find(id);
        EventParticipant participant = event.participant(userId).orElseThrow(NotFoundException::new);
        boolean self = user.getId().equals(userId);
        if (event.isOwner(userId) || (!self && !accessService.canManage(event, user))) {
            throw new ForbiddenException();
        }
        event.getParticipants().remove(participant);
    }

    @Transactional
    public void delete(Long id) {
        Event event = find(id);
        if (!event.isOwner(currentUser.id())) {
            throw new ForbiddenException();
        }
        completionRepository.deleteByEventId(event.getId());
        updateRepository.deleteByEvent_Id(event.getId());
        eventRepository.delete(event);
    }

    @Transactional
    public EventResponse toggle(Long id, Long stepId) {
        User user = currentUser.get();
        Event event = find(id);
        EventParticipant participant = event.participant(user.getId()).orElseThrow(ForbiddenException::new);
        LocalDate today = today();
        if (event.status(today) != EventStatus.ACTIVE) {
            throw new BadRequestException(ErrorCode.EVENT_NOT_ACTIVE);
        }
        EventStep step = event.getSteps().stream()
                .filter(candidate -> candidate.getId().equals(stepId))
                .findFirst()
                .orElseThrow(NotFoundException::new);
        Optional<StepCompletion> existing = step.getKind() == StepKind.DAILY
                ? completionRepository.findByStep_IdAndUser_IdAndCompletedOn(step.getId(), user.getId(), today)
                : completionRepository.findFirstByStep_IdAndUser_Id(step.getId(), user.getId());
        existing.ifPresentOrElse(completionRepository::delete, () -> completionRepository.save(
                StepCompletion.builder().step(step).user(user).completedOn(today).build()));
        completionRepository.flush();
        List<LeaderboardEntryResponse> leaderboard = leaderboardService.rank(event, today);
        boolean finished = entryOf(leaderboard, user.getId()).map(LeaderboardEntryResponse::completed).orElse(false);
        if (existing.isEmpty() && finished) {
            award(event, participant);
        }
        return response(event, user, today, leaderboard);
    }

    @Transactional
    public EventReminderResponse remind(Long id, EventReminderRequest request) {
        User sender = currentUser.get();
        Event event = managed(id, sender);
        LocalDate today = today();
        if (event.status(today) != EventStatus.ACTIVE) {
            throw new BadRequestException(ErrorCode.EVENT_NOT_ACTIVE);
        }
        Instant now = Instant.now();
        if (event.getLastReminderAt() != null && event.getLastReminderAt().isAfter(now.minus(REMINDER_COOLDOWN))) {
            throw new TooManyRequestsException(ErrorCode.TOO_SOON);
        }
        Map<Long, User> participants = event.getParticipants().stream()
                .map(EventParticipant::getUser)
                .collect(Collectors.toMap(User::getId, Function.identity()));
        List<User> idle = leaderboardService.rank(event, today).stream()
                .filter(entry -> !entry.activeToday() && !entry.user().id().equals(sender.getId()))
                .map(entry -> participants.get(entry.user().id()))
                .toList();
        if (idle.isEmpty()) {
            throw new BadRequestException(ErrorCode.NOTHING_TO_REMIND);
        }
        String message = TextUtils.clean(request.message());
        idle.forEach(participant -> notifier.eventReminder(event, participant, sender, message));
        event.setLastReminderAt(now);
        return new EventReminderResponse(idle.size());
    }

    private EventResponse saved(Event event, User editor, List<User> added) {
        added.stream()
                .filter(participant -> !participant.getId().equals(editor.getId()))
                .forEach(participant -> notifier.eventInvitation(event, participant, editor));
        return response(event, editor, today());
    }

    private void award(Event event, EventParticipant participant) {
        User owner = event.getOwner();
        User mentee = participant.getUser();
        if (participant.isAwarded() || !event.isAwardAchievement() || owner.getRole() != Role.MENTOR
                || !accessService.isMentorOf(owner.getId(), mentee.getId())) {
            return;
        }
        participant.setAwarded(true);
        achievementService.grant(owner, mentee, event.getTitle(), null, event.getIcon());
    }

    private EventSummaryResponse summary(Event event, User viewer, LocalDate today) {
        List<LeaderboardEntryResponse> leaderboard = leaderboardService.rank(event, today);
        return EventSummaryResponse.builder()
                .id(event.getId())
                .title(event.getTitle())
                .icon(event.getIcon())
                .startDate(event.getStartDate())
                .endDate(event.getEndDate())
                .status(event.status(today))
                .owner(UserSummaryResponse.from(event.getOwner()))
                .participants(event.getParticipants().stream()
                        .limit(PREVIEW_SIZE)
                        .map(participant -> UserSummaryResponse.from(participant.getUser()))
                        .toList())
                .participantCount(event.getParticipants().size())
                .stepCount(event.getSteps().size())
                .activeToday((int) leaderboard.stream().filter(LeaderboardEntryResponse::activeToday).count())
                .progress(progress(leaderboard))
                .canManage(accessService.canManage(event, viewer))
                .participant(event.hasParticipant(viewer.getId()))
                .canJoin(canJoin(event, viewer, today))
                .me(entryOf(leaderboard, viewer.getId()).orElse(null))
                .build();
    }

    private EventResponse response(Event event, User viewer, LocalDate today) {
        return response(event, viewer, today, leaderboardService.rank(event, today));
    }

    private EventResponse response(Event event, User viewer, LocalDate today,
                                   List<LeaderboardEntryResponse> leaderboard) {
        Optional<LeaderboardEntryResponse> me = entryOf(leaderboard, viewer.getId());
        List<StepResponse> steps = event.getSteps().stream()
                .sorted(Comparator.comparingInt(EventStep::getPosition))
                .map(step -> StepResponse.builder()
                        .id(step.getId())
                        .title(step.getTitle())
                        .description(step.getDescription())
                        .kind(step.getKind())
                        .xp(step.getXp())
                        .done(me.map(entry -> isDone(entry, step)).orElse(false))
                        .doneCount((int) leaderboard.stream().filter(entry -> isDone(entry, step)).count())
                        .build())
                .toList();
        return EventResponse.builder()
                .id(event.getId())
                .title(event.getTitle())
                .description(event.getDescription())
                .icon(event.getIcon())
                .startDate(event.getStartDate())
                .endDate(event.getEndDate())
                .status(event.status(today))
                .owner(UserSummaryResponse.from(event.getOwner()))
                .dailyReminder(event.isDailyReminder())
                .awardAchievement(event.isAwardAchievement())
                .openToJoin(event.isOpenToJoin())
                .canManage(accessService.canManage(event, viewer))
                .participant(me.isPresent())
                .canJoin(canJoin(event, viewer, today))
                .today(today)
                .updateXp(LeaderboardService.UPDATE_XP)
                .progress(progress(leaderboard))
                .steps(steps)
                .leaderboard(leaderboard)
                .me(me.orElse(null))
                .build();
    }

    private void apply(Event event, EventRequest request) {
        if (request.endDate() != null && request.endDate().isBefore(request.startDate())) {
            throw new BadRequestException(ErrorCode.BAD_DATES);
        }
        event.setTitle(request.title().strip());
        event.setDescription(TextUtils.clean(request.description()));
        event.setIcon(AchievementIcon.keyOrDefault(request.icon()));
        event.setStartDate(request.startDate());
        event.setEndDate(request.endDate());
        event.setDailyReminder(request.dailyReminder());
        event.setAwardAchievement(request.awardAchievement());
        event.setOpenToJoin(!Boolean.FALSE.equals(request.openToJoin()));
    }

    private List<User> syncParticipants(Event event, List<Long> requestedIds, User editor) {
        Set<Long> wanted = new LinkedHashSet<>();
        if (event.getOwner().getRole() == Role.MENTEE) {
            wanted.add(event.getOwner().getId());
        }
        if (requestedIds != null) {
            requestedIds.stream().filter(Objects::nonNull).forEach(wanted::add);
        }
        if (wanted.isEmpty()) {
            throw new BadRequestException(ErrorCode.MENTEE_REQUIRED);
        }
        event.getParticipants().removeIf(participant -> !wanted.contains(participant.getUser().getId()));
        return add(event, wanted, editor);
    }

    private List<User> add(Event event, Collection<Long> userIds, User editor) {
        List<User> added = new ArrayList<>();
        for (Long userId : userIds) {
            if (event.hasParticipant(userId)) {
                continue;
            }
            User candidate = userRepository.findById(userId).orElseThrow(NotFoundException::new);
            if (!canAdd(event, candidate, editor)) {
                throw new ForbiddenException(ErrorCode.NOT_CONNECTED);
            }
            event.getParticipants().add(EventParticipant.builder().event(event).user(candidate).build());
            added.add(candidate);
        }
        return added;
    }

    private boolean canJoin(Event event, User user, LocalDate today) {
        return event.status(today) != EventStatus.ENDED && accessService.mayJoin(event, user);
    }

    private boolean canAdd(Event event, User candidate, User editor) {
        if (candidate.getRole() != Role.MENTEE) {
            return false;
        }
        if (event.isOwner(candidate.getId())) {
            return true;
        }
        if (editor.getRole() == Role.MENTOR) {
            return accessService.isMentorOf(editor.getId(), candidate.getId());
        }
        return accessService.connected(editor.getId(), candidate.getId());
    }

    private void syncSteps(Event event, List<EventStepRequest> requests) {
        List<EventStepRequest> wanted = requests == null ? List.of() : requests;
        Set<Long> kept = wanted.stream().map(EventStepRequest::id).filter(Objects::nonNull).collect(Collectors.toSet());
        List<EventStep> removed = event.getSteps().stream().filter(step -> !kept.contains(step.getId())).toList();
        removed.forEach(step -> completionRepository.deleteByStepId(step.getId()));
        event.getSteps().removeAll(removed);
        Map<Long, EventStep> existing = event.getSteps().stream()
                .collect(Collectors.toMap(EventStep::getId, Function.identity()));
        for (int position = 0; position < wanted.size(); position++) {
            EventStepRequest request = wanted.get(position);
            EventStep step = request.id() == null ? null : existing.get(request.id());
            if (step == null) {
                step = EventStep.builder().event(event).build();
                event.getSteps().add(step);
            }
            step.setTitle(request.title().strip());
            step.setDescription(TextUtils.clean(request.description()));
            step.setKind(request.kind());
            step.setXp(request.xp());
            step.setPosition(position);
        }
    }

    private static boolean isDone(LeaderboardEntryResponse entry, EventStep step) {
        return step.getKind() == StepKind.DAILY
                ? entry.doneToday().contains(step.getId())
                : entry.completions().containsKey(step.getId());
    }

    private static int progress(List<LeaderboardEntryResponse> leaderboard) {
        int total = leaderboard.stream().mapToInt(LeaderboardEntryResponse::total).sum();
        if (total == 0) {
            return 0;
        }
        int done = leaderboard.stream().mapToInt(entry -> Math.min(entry.done(), entry.total())).sum();
        return Math.round(done * PERCENT / total);
    }

    private static Optional<LeaderboardEntryResponse> entryOf(List<LeaderboardEntryResponse> leaderboard, Long userId) {
        return leaderboard.stream().filter(entry -> entry.user().id().equals(userId)).findFirst();
    }

    private Event find(Long id) {
        return eventRepository.findById(id).orElseThrow(NotFoundException::new);
    }

    private Event managed(Long id, User user) {
        Event event = find(id);
        if (!accessService.canManage(event, user)) {
            throw new ForbiddenException();
        }
        return event;
    }

    private LocalDate today() {
        return LocalDate.now(properties.zone());
    }
}

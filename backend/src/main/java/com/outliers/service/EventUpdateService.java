package com.outliers.service;

import com.outliers.config.AppProperties;
import com.outliers.dto.request.EventUpdateRequest;
import com.outliers.dto.response.EventUpdateResponse;
import com.outliers.handler.exception.BadRequestException;
import com.outliers.handler.exception.ForbiddenException;
import com.outliers.handler.exception.NotFoundException;
import com.outliers.model.Attachment;
import com.outliers.model.Event;
import com.outliers.model.EventUpdate;
import com.outliers.model.User;
import com.outliers.repository.EventRepository;
import com.outliers.repository.EventUpdateRepository;
import com.outliers.security.CurrentUser;
import com.outliers.util.TextUtils;
import com.outliers.util.enums.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class EventUpdateService {
    private static final Limit PAGE = Limit.of(30);

    private final CurrentUser currentUser;
    private final EventRepository eventRepository;
    private final EventUpdateRepository updateRepository;
    private final AccessService accessService;
    private final AttachmentService attachmentService;
    private final AppProperties properties;

    @Transactional(readOnly = true)
    public List<EventUpdateResponse> list(Long eventId, Long before) {
        User user = currentUser.get();
        Event event = find(eventId);
        if (!accessService.canView(event, user)) {
            throw new ForbiddenException();
        }
        boolean manager = accessService.canManage(event, user);
        List<EventUpdate> updates = before == null
                ? updateRepository.findByEvent_IdOrderByIdDesc(eventId, PAGE)
                : updateRepository.findByEvent_IdAndIdLessThanOrderByIdDesc(eventId, before, PAGE);
        return updates.stream()
                .map(update -> EventUpdateResponse.from(update, manager || isAuthor(update, user)))
                .toList();
    }

    @Transactional
    public EventUpdateResponse create(Long eventId, EventUpdateRequest request) {
        User user = currentUser.get();
        Event event = find(eventId);
        if (!event.hasParticipant(user.getId()) && !accessService.canManage(event, user)) {
            throw new ForbiddenException();
        }
        String content = TextUtils.clean(request.content());
        List<Attachment> files = attachmentService.files(request.files());
        if (content == null && files.isEmpty()) {
            throw new BadRequestException(ErrorCode.EMPTY_POST);
        }
        EventUpdate update = EventUpdate.builder()
                .event(event)
                .author(user)
                .content(content == null ? "" : content)
                .postedOn(LocalDate.now(properties.zone()))
                .build();
        update.getFiles().addAll(files);
        return EventUpdateResponse.from(updateRepository.save(update), true);
    }

    @Transactional
    public void delete(Long eventId, Long updateId) {
        User user = currentUser.get();
        EventUpdate update = updateRepository.findById(updateId)
                .filter(candidate -> candidate.getEvent().getId().equals(eventId))
                .orElseThrow(NotFoundException::new);
        if (!isAuthor(update, user) && !accessService.canManage(update.getEvent(), user)) {
            throw new ForbiddenException();
        }
        updateRepository.delete(update);
    }

    private Event find(Long id) {
        return eventRepository.findById(id).orElseThrow(NotFoundException::new);
    }

    private static boolean isAuthor(EventUpdate update, User user) {
        return update.getAuthor().getId().equals(user.getId());
    }
}

package com.outliers.controller;

import com.outliers.dto.request.EventParticipantsRequest;
import com.outliers.dto.request.EventReminderRequest;
import com.outliers.dto.request.EventRequest;
import com.outliers.dto.request.EventUpdateRequest;
import com.outliers.dto.response.EventReminderResponse;
import com.outliers.dto.response.EventResponse;
import com.outliers.dto.response.EventSummaryResponse;
import com.outliers.dto.response.EventUpdateResponse;
import com.outliers.service.EventService;
import com.outliers.service.EventUpdateService;
import com.outliers.util.constants.ApiPaths;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping(ApiPaths.EVENTS)
@RequiredArgsConstructor
public class EventController {
    private final EventService eventService;
    private final EventUpdateService eventUpdateService;

    @GetMapping
    public ResponseEntity<List<EventSummaryResponse>> list() {
        return ResponseEntity.ok(eventService.list());
    }

    @PostMapping
    public ResponseEntity<EventResponse> create(@Valid @RequestBody EventRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(eventService.create(request));
    }

    @GetMapping(ApiPaths.BY_ID)
    public ResponseEntity<EventResponse> get(@PathVariable Long id) {
        return ResponseEntity.ok(eventService.get(id));
    }

    @PutMapping(ApiPaths.BY_ID)
    public ResponseEntity<EventResponse> update(@PathVariable Long id, @Valid @RequestBody EventRequest request) {
        return ResponseEntity.ok(eventService.update(id, request));
    }

    @DeleteMapping(ApiPaths.BY_ID)
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        eventService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping(ApiPaths.STEP_TOGGLE)
    public ResponseEntity<EventResponse> toggle(@PathVariable Long id, @PathVariable Long stepId) {
        return ResponseEntity.ok(eventService.toggle(id, stepId));
    }

    @PostMapping(ApiPaths.JOIN)
    public ResponseEntity<EventResponse> join(@PathVariable Long id) {
        return ResponseEntity.ok(eventService.join(id));
    }

    @PostMapping(ApiPaths.PARTICIPANTS)
    public ResponseEntity<EventResponse> addParticipants(@PathVariable Long id,
                                                         @Valid @RequestBody EventParticipantsRequest request) {
        return ResponseEntity.ok(eventService.addParticipants(id, request));
    }

    @DeleteMapping(ApiPaths.PARTICIPANT_BY_ID)
    public ResponseEntity<Void> removeParticipant(@PathVariable Long id, @PathVariable Long userId) {
        eventService.removeParticipant(id, userId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping(ApiPaths.REMIND)
    public ResponseEntity<EventReminderResponse> remind(@PathVariable Long id,
                                                        @Valid @RequestBody EventReminderRequest request) {
        return ResponseEntity.ok(eventService.remind(id, request));
    }

    @GetMapping(ApiPaths.UPDATES)
    public ResponseEntity<List<EventUpdateResponse>> updates(@PathVariable Long id,
                                                             @RequestParam(required = false) Long before) {
        return ResponseEntity.ok(eventUpdateService.list(id, before));
    }

    @PostMapping(ApiPaths.UPDATES)
    public ResponseEntity<EventUpdateResponse> post(@PathVariable Long id,
                                                    @Valid @RequestBody EventUpdateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(eventUpdateService.create(id, request));
    }

    @DeleteMapping(ApiPaths.UPDATE_BY_ID)
    public ResponseEntity<Void> deleteUpdate(@PathVariable Long id, @PathVariable Long updateId) {
        eventUpdateService.delete(id, updateId);
        return ResponseEntity.noContent().build();
    }
}

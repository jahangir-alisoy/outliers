package com.outliers.service;

import com.outliers.security.CurrentUser;
import com.outliers.util.enums.LiveEventType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Duration;
import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class LiveService {
    private static final long TIMEOUT_MS = Duration.ofMinutes(30).toMillis();
    private static final String HEARTBEAT = "ping";

    private final CurrentUser currentUser;
    private final Map<Long, Set<SseEmitter>> emitters = new ConcurrentHashMap<>();

    public SseEmitter connect() {
        Long userId = currentUser.id();
        SseEmitter emitter = new SseEmitter(TIMEOUT_MS);
        emitters.computeIfAbsent(userId, _ -> ConcurrentHashMap.newKeySet()).add(emitter);
        emitter.onCompletion(() -> remove(userId, emitter));
        emitter.onTimeout(emitter::complete);
        emitter.onError(_ -> remove(userId, emitter));
        deliver(userId, emitter, LiveEventType.READY, Map.of());
        return emitter;
    }

    public void publish(Collection<Long> userIds, LiveEventType type, Object payload) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            userIds.forEach(userId -> send(userId, type, payload));
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                userIds.forEach(userId -> send(userId, type, payload));
            }
        });
    }

    @Scheduled(fixedRate = 25, timeUnit = TimeUnit.SECONDS)
    public void heartbeat() {
        emitters.forEach((userId, set) -> set.forEach(emitter -> {
            try {
                emitter.send(SseEmitter.event().comment(HEARTBEAT));
            } catch (IOException | IllegalStateException _) {
                remove(userId, emitter);
            }
        }));
    }

    private void send(Long userId, LiveEventType type, Object payload) {
        Set<SseEmitter> set = emitters.get(userId);
        if (set != null) {
            set.forEach(emitter -> deliver(userId, emitter, type, payload));
        }
    }

    private void deliver(Long userId, SseEmitter emitter, LiveEventType type, Object payload) {
        try {
            emitter.send(SseEmitter.event().name(type.key()).data(payload, MediaType.APPLICATION_JSON));
        } catch (IOException | IllegalStateException exception) {
            log.debug("Live connection of user {} closed: {}", userId, exception.getMessage());
            remove(userId, emitter);
        }
    }

    private void remove(Long userId, SseEmitter emitter) {
        emitters.computeIfPresent(userId, (_, set) -> {
            set.remove(emitter);
            return set.isEmpty() ? null : set;
        });
    }
}

package com.outliers.service;

import com.outliers.dto.request.MessageRequest;
import com.outliers.dto.response.ConversationResponse;
import com.outliers.dto.response.MessageResponse;
import com.outliers.dto.response.ReadReceiptResponse;
import com.outliers.dto.response.TypingResponse;
import com.outliers.dto.response.UserSummaryResponse;
import com.outliers.handler.exception.BadRequestException;
import com.outliers.handler.exception.ForbiddenException;
import com.outliers.handler.exception.NotFoundException;
import com.outliers.model.Message;
import com.outliers.model.User;
import com.outliers.repository.MessageRepository;
import com.outliers.repository.UserRepository;
import com.outliers.repository.projection.IdCount;
import com.outliers.security.CurrentUser;
import com.outliers.util.enums.ErrorCode;
import com.outliers.util.enums.LiveEventType;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ChatService {
    private static final int RECENT_LIMIT = 1000;
    private static final int THREAD_LIMIT = 200;

    private final CurrentUser currentUser;
    private final UserRepository userRepository;
    private final MessageRepository messageRepository;
    private final AccessService accessService;
    private final LiveService liveService;

    @Transactional(readOnly = true)
    public List<ConversationResponse> conversations() {
        Long userId = currentUser.id();
        Map<Long, Long> unread = messageRepository.countUnreadBySender(userId).stream()
                .collect(Collectors.toMap(IdCount::id, IdCount::count));
        Map<Long, Message> latest = new LinkedHashMap<>();
        messageRepository.findRecent(userId, PageRequest.of(0, RECENT_LIMIT))
                .forEach(message -> latest.putIfAbsent(message.other(userId).getId(), message));
        return latest.entrySet().stream()
                .map(entry -> new ConversationResponse(UserSummaryResponse.from(entry.getValue().other(userId)),
                        MessageResponse.from(entry.getValue()), unread.getOrDefault(entry.getKey(), 0L)))
                .toList();
    }

    @Transactional
    public List<MessageResponse> thread(Long otherId, Long afterId) {
        Long userId = currentUser.id();
        List<Message> messages;
        if (afterId != null) {
            messages = messageRepository.findThreadAfter(userId, otherId, afterId);
        } else {
            messages = new ArrayList<>(messageRepository.findThread(userId, otherId, PageRequest.of(0, THREAD_LIMIT)));
            Collections.reverse(messages);
        }
        Instant now = Instant.now();
        if (messageRepository.markRead(userId, otherId, now) > 0) {
            liveService.publish(List.of(otherId), LiveEventType.READ, new ReadReceiptResponse(userId, now));
        }
        return messages.stream().map(MessageResponse::from).toList();
    }

    @Transactional
    public MessageResponse send(Long recipientId, MessageRequest request) {
        User sender = currentUser.get();
        if (recipientId.equals(sender.getId())) {
            throw new BadRequestException();
        }
        User recipient = userRepository.findById(recipientId).orElseThrow(NotFoundException::new);
        if (!accessService.connected(sender.getId(), recipient.getId())) {
            throw new ForbiddenException(ErrorCode.NOT_CONNECTED);
        }
        Message message = messageRepository.save(Message.builder()
                .sender(sender)
                .recipient(recipient)
                .content(request.content().strip())
                .build());
        MessageResponse response = MessageResponse.from(message);
        liveService.publish(List.of(recipient.getId(), sender.getId()), LiveEventType.MESSAGE, response);
        return response;
    }

    public void typing(Long otherId) {
        Long userId = currentUser.id();
        if (!accessService.connected(userId, otherId)) {
            throw new ForbiddenException(ErrorCode.NOT_CONNECTED);
        }
        liveService.publish(List.of(otherId), LiveEventType.TYPING, new TypingResponse(userId));
    }
}

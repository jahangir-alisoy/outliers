package com.outliers.web;

import com.outliers.handler.exception.BadRequestException;
import com.outliers.handler.exception.ForbiddenException;
import com.outliers.handler.exception.NotFoundException;
import com.outliers.model.Message;
import com.outliers.model.User;
import com.outliers.repository.MessageRepository;
import com.outliers.repository.UserRepository;
import com.outliers.security.CurrentUser;
import com.outliers.service.Access;
import com.outliers.util.enums.ErrorCode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/chat")
public class ChatController {
    public record SendRequest(@NotBlank @Size(max = 4000) String content) {}

    private final CurrentUser current;
    private final UserRepository users;
    private final MessageRepository messages;
    private final Access access;

    public ChatController(CurrentUser current, UserRepository users, MessageRepository messages, Access access) {
        this.current = current;
        this.users = users;
        this.messages = messages;
        this.access = access;
    }

    @GetMapping
    public List<Dtos.Conversation> conversations() {
        Long me = current.id();
        Map<Long, Long> unread = new HashMap<>();
        for (Object[] row : messages.unreadBySender(me)) unread.put((Long) row[0], (Long) row[1]);

        Map<Long, Message> latest = new LinkedHashMap<>();
        for (Message m : messages.recent(me, PageRequest.of(0, 1000))) {
            Long other = m.getSender().getId().equals(me) ? m.getRecipient().getId() : m.getSender().getId();
            latest.putIfAbsent(other, m);
        }
        List<Dtos.Conversation> out = new ArrayList<>();
        latest.forEach((otherId, m) -> {
            User other = m.getSender().getId().equals(me) ? m.getRecipient() : m.getSender();
            out.add(new Dtos.Conversation(Dtos.lite(other), Dtos.message(m), unread.getOrDefault(otherId, 0L)));
        });
        return out;
    }

    @GetMapping("/{userId}")
    public List<Dtos.MessageDto> thread(@PathVariable Long userId, @RequestParam(required = false) Long after) {
        Long me = current.id();
        List<Message> list;
        if (after != null) {
            list = messages.threadAfter(me, userId, after);
        } else {
            list = new ArrayList<>(messages.thread(me, userId, PageRequest.of(0, 200)));
            Collections.reverse(list);
        }
        messages.markRead(me, userId, Instant.now());
        return list.stream().map(Dtos::message).toList();
    }

    @PostMapping("/{userId}")
    public Dtos.MessageDto send(@PathVariable Long userId, @Valid @RequestBody SendRequest r) {
        User me = current.get();
        if (userId.equals(me.getId())) throw new BadRequestException();
        User to = users.findById(userId).orElseThrow(NotFoundException::new);
        if (!access.connected(me.getId(), to.getId())) throw new ForbiddenException(ErrorCode.NOT_CONNECTED);
        Message m = new Message();
        m.setSender(me);
        m.setRecipient(to);
        m.setContent(r.content().trim());
        return Dtos.message(messages.save(m));
    }
}

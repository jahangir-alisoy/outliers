package com.outliers.controller;

import com.outliers.dto.request.MessageRequest;
import com.outliers.dto.response.ConversationResponse;
import com.outliers.dto.response.MessageResponse;
import com.outliers.service.ChatService;
import com.outliers.util.constants.ApiPaths;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping(ApiPaths.CHAT)
@RequiredArgsConstructor
public class ChatController {
    private final ChatService chatService;

    @GetMapping
    public ResponseEntity<List<ConversationResponse>> conversations() {
        return ResponseEntity.ok(chatService.conversations());
    }

    @GetMapping(ApiPaths.BY_USER_ID)
    public ResponseEntity<List<MessageResponse>> thread(@PathVariable Long userId,
                                                        @RequestParam(required = false) Long after) {
        return ResponseEntity.ok(chatService.thread(userId, after));
    }

    @PostMapping(ApiPaths.TYPING)
    public ResponseEntity<Void> typing(@PathVariable Long userId) {
        chatService.typing(userId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping(ApiPaths.BY_USER_ID)
    public ResponseEntity<MessageResponse> send(@PathVariable Long userId, @Valid @RequestBody MessageRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(chatService.send(userId, request));
    }
}

package com.example.aichat.controller;

import com.example.aichat.dto.AuthDtos.ChatMessageView;
import com.example.aichat.dto.AuthDtos.ChatRequest;
import com.example.aichat.entity.ChatMessage;
import com.example.aichat.entity.User;
import com.example.aichat.repository.ChatMessageRepository;
import com.example.aichat.service.ChatService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.util.List;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final ChatService chatService;
    private final ChatMessageRepository messageRepository;

    public ChatController(ChatService chatService, ChatMessageRepository messageRepository) {
        this.chatService = chatService;
        this.messageRepository = messageRepository;
    }

    @PostMapping
    public Mono<ResponseEntity<String>> chat(@AuthenticationPrincipal User user, @RequestBody ChatRequest req) {
        if (req.message() == null || req.message().isBlank()) {
            return Mono.just(ResponseEntity.badRequest().body("Message cannot be empty"));
        }
        return chatService.chat(user, req.message())
                .map(ResponseEntity::ok)
                .onErrorResume(e -> Mono.just(ResponseEntity.status(500).body("Error: " + e.getMessage())));
    }

    @GetMapping("/history")
    public ResponseEntity<List<ChatMessageView>> history(@AuthenticationPrincipal User user) {
        List<ChatMessageView> views = messageRepository.findByUserOrderByCreatedAtAsc(user)
                .stream()
                .map(m -> new ChatMessageView(
                        m.getRole() == ChatMessage.Role.USER ? "user" : "model",
                        m.getContent(),
                        m.getCreatedAt().toString()))
                .toList();
        return ResponseEntity.ok(views);
    }
}

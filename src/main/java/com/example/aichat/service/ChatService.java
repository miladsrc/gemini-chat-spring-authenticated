package com.example.aichat.service;

import com.example.aichat.dto.GeminiRequest;
import com.example.aichat.dto.GeminiResponse;
import com.example.aichat.entity.ChatMessage;
import com.example.aichat.entity.User;
import com.example.aichat.repository.ChatMessageRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.List;

@Service
public class ChatService {

    // Cap how much history we resend — Gemini has a token limit per request,
    // and cost/latency grow with every past message you resend. This is a
    // simple fixed-window truncation, not real summarization.
    private static final int MAX_HISTORY_MESSAGES = 20;

    private final WebClient webClient;
    private final ChatMessageRepository messageRepository;

    @Value("${gemini.api-key}")
    private String apiKey;

    @Value("${gemini.model}")
    private String model;

    public ChatService(WebClient geminiWebClient, ChatMessageRepository messageRepository) {
        this.webClient = geminiWebClient;
        this.messageRepository = messageRepository;
    }

    public Mono<String> chat(User user, String prompt) {
        List<ChatMessage> history = messageRepository.findByUserOrderByCreatedAtAsc(user);

        int from = Math.max(0, history.size() - MAX_HISTORY_MESSAGES);
        List<ChatMessage> windowed = history.subList(from, history.size());

        List<GeminiRequest.Content> contents = new ArrayList<>();
        for (ChatMessage msg : windowed) {
            String role = msg.getRole() == ChatMessage.Role.USER ? "user" : "model";
            contents.add(new GeminiRequest.Content(role, List.of(new GeminiRequest.Part(msg.getContent()))));
        }
        contents.add(new GeminiRequest.Content("user", List.of(new GeminiRequest.Part(prompt))));

        GeminiRequest request = new GeminiRequest(contents);

        return webClient.post()
                .uri(uriBuilder -> uriBuilder.path("/models/{model}:generateContent").build(model))
                .header("X-goog-api-key", apiKey)
                .bodyValue(request)
                .retrieve()
                .onStatus(HttpStatusCode::isError, response ->
                        response.bodyToMono(String.class)
                                .defaultIfEmpty("(no body)")
                                .flatMap(body -> Mono.error(new RuntimeException("Gemini API error: " + body))))
                .bodyToMono(GeminiResponse.class)
                .map(resp -> resp.candidates().get(0).content().parts().get(0).text())
                .flatMap(reply -> {
                    messageRepository.save(new ChatMessage(user, ChatMessage.Role.USER, prompt));
                    messageRepository.save(new ChatMessage(user, ChatMessage.Role.MODEL, reply));
                    return Mono.just(reply);
                });
    }
}

package com.example.aichat.dto;

public class AuthDtos {
    public record AuthRequest(String username, String password) {}
    public record AuthResponse(String token, String username) {}
    public record ChatRequest(String message) {}
    public record ChatMessageView(String role, String content, String createdAt) {}
}

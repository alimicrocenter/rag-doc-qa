package com.ragdocqa.backend.controller;

import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ragdocqa.backend.config.CurrentUserId;
import com.ragdocqa.backend.dto.ChatAnswer;
import com.ragdocqa.backend.dto.ChatRequest;
import com.ragdocqa.backend.service.ChatHistoryService;
import com.ragdocqa.backend.service.ChatService;

import jakarta.validation.Valid;
import reactor.core.publisher.Flux;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import com.ragdocqa.backend.dto.ChatMessageResponse;
import com.ragdocqa.backend.dto.ChatSessionResponse;


@RestController 
@RequestMapping("/api/chat")
public class ChatController {
    
    public final ChatService chatService;
    private final ChatHistoryService history;

    public ChatController(ChatService chatService, ChatHistoryService history){  
        this.chatService = chatService;
        this.history = history;
    }

    @PostMapping 
    public ChatAnswer ask(@CurrentUserId Long userId, @Valid @RequestBody ChatRequest request) {  
        return chatService.ask(userId, request.question(), request.documentId(), request.sessionId());
    }

    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<Object>> stream(@CurrentUserId Long userId,@Valid @RequestBody ChatRequest request) {
        return chatService.askStream(userId, request.question(), request.documentId(), request.sessionId());
    }

    @GetMapping("/sessions")
    public List<ChatSessionResponse> sessions(@CurrentUserId Long userId) {  
        return history.sessions(userId);
    }

    @GetMapping("/sessions/{id}/messages")
    public List<ChatMessageResponse> messages(@CurrentUserId Long userId,@PathVariable Long id) {
        return history.messages(userId, id);
    }
    
    
}

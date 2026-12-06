package com.ragdocqa.backend.controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ragdocqa.backend.dto.ChatAnswer;
import com.ragdocqa.backend.dto.ChatRequest;
import com.ragdocqa.backend.service.ChatService;

import jakarta.validation.Valid;


@RestController 
@RequestMapping("/api/chat")
public class ChatController {
    
    public final ChatService chatService;

    public ChatController(ChatService chatService){  
        this.chatService = chatService;
    }

    @PostMapping 
    public ChatAnswer ask(@Valid @RequestBody ChatRequest request) {  
        return chatService.ask(request.question(), request.documentId());
    }
}

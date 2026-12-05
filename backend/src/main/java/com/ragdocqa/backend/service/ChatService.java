package com.ragdocqa.backend.service;

import java.time.Duration;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ChatClient.Builder;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.stereotype.Service;

import com.ragdocqa.backend.dto.ChatAnswer;

import lombok.extern.slf4j.Slf4j;

@Service 
@Slf4j
public class ChatService {
    
    private final ChatClient chatClient;

    public ChatService(Builder builder) {  
        this.chatClient = builder.build();
    }

    public ChatAnswer ask(String question) {  
        long start = System.nanoTime();

        ChatResponse response = chatClient.prompt()
        .user(question)
        .call()
        .chatResponse();

        long elapsedMs = (System.nanoTime() - start) / 1_000_000;

        ChatResponseMetadata md = response.getMetadata();
         Long loadMs = millis(md.get("load-duration"));
        Long generationMs = millis(md.get("eval-duration"));
        Integer generatedTokens = md.getUsage().getCompletionTokens();

        Double tokensPerSecond = null;

        if(generatedTokens !=null && generationMs != null && generationMs > 0){  
            tokensPerSecond = Math.round(generatedTokens * 1000.0 / generationMs * 10) / 10.0;
        }

       log.info("Chat answered in {} ms (load {} ms, {} tokens at {} tok/s)",
                elapsedMs, loadMs, generatedTokens, tokensPerSecond);
        
        return new ChatAnswer(  
            response.getResult().getOutput().getText(),
            md.getModel(),
            elapsedMs, loadMs, generatedTokens, tokensPerSecond
        );

    }


    private static Long millis(Object value) {  
    return value instanceof Duration d ? d.toMillis() : null;
}
}




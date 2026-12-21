package com.ragdocqa.backend.service;

import java.time.Instant;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ragdocqa.backend.dto.ChatAnswer;
import com.ragdocqa.backend.dto.ChatMessageResponse;
import com.ragdocqa.backend.dto.ChatSessionResponse;
import com.ragdocqa.backend.dto.Source;
import com.ragdocqa.backend.exception.ChatSessionNotFoundException;
import com.ragdocqa.backend.model.ChatMessage;
import com.ragdocqa.backend.model.ChatSession;
import com.ragdocqa.backend.model.MessageRole;
import com.ragdocqa.backend.repository.ChatMessageRepository;
import com.ragdocqa.backend.repository.ChatSessionRepository;

import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class ChatHistoryService {
    private static final int TITLE_LENGTH = 60;

    private final ChatSessionRepository sessionRepository;
    private final ChatMessageRepository messageRepository;
    private final int historySize;

    public ChatHistoryService(ChatSessionRepository sessionRepository, ChatMessageRepository messageRepository, @Value("${app.chat.history-size}") int historySize){
        this.sessionRepository = sessionRepository;
        this.messageRepository = messageRepository;
        this.historySize = historySize;
    }

    @Transactional(readOnly = true)
    public List<ChatMessage> recentMessages(Long userId, Long sessionId){
        if(sessionId == null || historySize <=0){  
            return List.of();
        }
        checkOwner(userId, sessionId);
           List<ChatMessage> newestFirst = messageRepository.findBySessionIdOrderByIdDesc(sessionId, Limit.of(historySize));
        return newestFirst.reversed();
    }

    // sessionId null -> start a new session titled after the question.
    // Returns the id of the session the question was saved in.
    @Transactional
    public Long saveQuestion(Long userId, Long sessionId, String question) {
        ChatSession session;
        if(sessionId == null) {
            session = new ChatSession();
            session.setTitle(titleFrom(question));
            session.setUserId(userId);
            session = sessionRepository.save(session);
        }
        else{
            session = checkOwner(userId, sessionId);
            session.setUpdatedAt(Instant.now());
        }

        saveMessage(session, MessageRole.USER, question, null);
        return session.getId();
    }

    @Transactional
    public ChatAnswer saveAnswer(ChatAnswer answer){
        ChatSession session = sessionRepository.getReferenceById(answer.sessionId());
        saveMessage(session, MessageRole.ASSISTANT, answer.answer(), answer.sources());
        log.info("Saved the answer in chat session {}", answer.sessionId());
        return answer;
    }

    private void saveMessage(ChatSession session, MessageRole role, String content, List<Source> sources){
        ChatMessage message = new ChatMessage();
        message.setSession(session);
        message.setRole(role);
        message.setContent(content);
        message.setSources(sources);
        messageRepository.save(message);
    }

    private static String titleFrom(String question) {
        String oneLine = question.strip().replaceAll("\\s+", " ");
        if(oneLine.length() <= TITLE_LENGTH){
            return oneLine;
        }
        return oneLine.substring(0, TITLE_LENGTH - 3) + "...";
    }


    @Transactional(readOnly = true)
    public List<ChatSessionResponse> sessions(Long userId) {  
       return sessionRepository.findByUserIdOrderByUploadedAtDescIdDesc(userId)
       .stream()
       .map(ChatSessionResponse::from) 
       .toList();
    }

    @Transactional(readOnly = true) 
    public List<ChatMessageResponse> messages(Long userId, Long sessionId) {  
        checkOwner(userId, sessionId);
        return messageRepository.findBySessionIdOrderByIdAsc(sessionId)
        .stream() 
        .map(ChatMessageResponse::from)
        .toList();
    }

    private ChatSession checkOwner(Long userId, Long sessionId) { 
        return sessionRepository.findByIdAndUserId(sessionId, userId).orElseThrow(() -> new ChatSessionNotFoundException(sessionId));
    }
}

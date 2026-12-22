package com.ragdocqa.backend.service;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import org.mockito.Mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.http.codec.ServerSentEvent;

import com.ragdocqa.backend.dto.ChatAnswer;
import com.ragdocqa.backend.dto.SearchResult;
import com.ragdocqa.backend.dto.Source;

@ExtendWith(MockitoExtension.class)
class ChatServiceTest {

    @Mock ChatModel chatModel; // instead of Ollama
    @Mock SearchService searchService;
    @Mock ChatHistoryService history;
    @Mock QueryRewriter rewriter;

    ChatService chatService;

    @BeforeEach
    void setUp() {
        chatService = new ChatService(ChatClient.builder(chatModel), searchService, history, rewriter, 4);
        when(history.saveAnswer(any())).then(returnsFirstArg()); // like the real one, returns the answer it got
    }

    @Test
    void withoutChunksTheModelIsNotCalled() {
        when(searchService.search(any(), any(), anyInt(), any(), any())).thenReturn(List.of());

        ChatAnswer answer = chatService.ask(1L, "What is the capital of France?", null, null);

        assertThat(answer.answer()).isEqualTo(ChatService.NO_ANSWER);
        verify(chatModel, never()).call(any(Prompt.class));
    }

    @Test
    void onlyCitedChunksBecomeSources() {
        when(searchService.search(any(), any(), anyInt(), any(), any())).thenReturn(List.of(chunk(3), chunk(9)));
        ChatResponse reply = new ChatResponse(List.of(new Generation(new AssistantMessage("Every three months [2]."))));
        when(chatModel.getOptions()).thenReturn(ChatOptions.builder().build()); // ChatClient needs them
        when(chatModel.call(any(Prompt.class))).thenReturn(reply);

        ChatAnswer answer = chatService.ask(1L, "How often do I descale the boiler?", null, null);

        assertThat(answer.sources()).extracting(Source::page).containsExactly(9);
    }

    private static SearchResult chunk(int page) {
        return new SearchResult("id", "text of page " + page, 0.8, 7L, "manual.pdf", page);
    }

    @Test 
    void theStreamAlwaysStartsWithTheSession() {  
         when(searchService.search(any(), any(), anyInt(), any(), any())).thenReturn(List.of()); 

        var events = chatService.askStream(1L, "What is the captial of france", null, null).collectList().block(); 

        assertThat(events).extracting(ServerSentEvent::event).containsExactly("session", "token", "done");

    }
}
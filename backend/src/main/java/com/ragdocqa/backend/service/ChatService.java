package com.ragdocqa.backend.service;

import java.time.Duration;
import java.util.List;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ChatClient.Builder;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.ragdocqa.backend.dto.ChatAnswer;
import com.ragdocqa.backend.dto.SearchResult;

import lombok.extern.slf4j.Slf4j;

@Service 
@Slf4j
public class ChatService {

    static final String NO_ANSWER = "I dont know.";

    private static final String SYSTEM_PROMPT = """
    You answer questions about the user's documents.
    Rules: 
    - Use only the information in the Context. Do not use outside knowledge.
    - If the CONTEXT does not contain the answer, replay excatly: I dont know.
    - Keep the answer short and clear.
    """;

    private static final String USER_TEMPLATE = """
    CONTEXT:
    {context}

    QUESTION: {question}
    """;
    private final ChatClient chatClient;
    private final SearchService searchService;
    private final int topK;

    public ChatService(ChatClient.Builder builder, SearchService searchService,
            @Value("${app.chat.top-k}") int topK) {
        this.chatClient = builder.defaultSystem(SYSTEM_PROMPT).build();
        this.searchService = searchService;
        this.topK = topK;
    }

    public ChatAnswer ask(String question, Long documentId) {  
        long start = System.nanoTime();

        List<SearchResult> chunks = searchService.search(question, topK, null, documentId);
        long retrievalMs = (System.nanoTime() - start) / 1_000_000;

        if(chunks.isEmpty()){  
            log.info("No chunks passed the score threshold. asnwering without the model");
            return ChatAnswer.withoutModel(NO_ANSWER, retrievalMs);
        }

        String context = buildContext(chunks);
        log.debug("Context sent to the model:\n{}", context);

        ChatResponse response = chatClient.prompt()
                .user(u -> u.text(USER_TEMPLATE)
                        .param("context", context)
                        .param("question", question))
                .call()
                .chatResponse();

        long elapsedMs = (System.nanoTime() - start) / 1_000_000;

       ChatResponseMetadata md = response.getMetadata();
        Long loadMs = millis(md.get("load-duration"));
        Long promptMs = millis(md.get("prompt-eval-duration"));
        Long generationMs = millis(md.get("eval-duration"));
        Integer promptTokens = md.getUsage().getPromptTokens();
        Integer generatedTokens = md.getUsage().getCompletionTokens();

        Double tokensPerSecond = null;

        if(generatedTokens !=null && generationMs != null && generationMs > 0){  
            tokensPerSecond = Math.round(generatedTokens * 1000.0 / generationMs * 10) / 10.0;
        }

       log.info("RAG answer in {} ms (search {} ms, {} chunks, prompt {} tokens in {} ms, {} tokens at {} tok/s)",
                elapsedMs, retrievalMs, chunks.size(), promptTokens, promptMs, generatedTokens, tokensPerSecond);

        return new ChatAnswer(
                response.getResult().getOutput().getText(),
                md.getModel(),
                chunks.size(),
                elapsedMs, retrievalMs, loadMs,
                promptTokens, promptMs,
                generatedTokens, tokensPerSecond);
    }

    private static String buildContext(List<SearchResult> chunks) {  
        StringBuilder sb = new StringBuilder();
        for(int i = 0; i < chunks.size(); i++){  
            SearchResult c = chunks.get(i);
            sb.append("[%d] %s, page %s\n".formatted(i + 1, c.filename(), c.page()));
            sb.append(c.text().strip()).append("\n\n");
        }
        return sb.toString();
    }


    private static Long millis(Object value) {  
    return value instanceof Duration d ? d.toMillis() : null;
}


}




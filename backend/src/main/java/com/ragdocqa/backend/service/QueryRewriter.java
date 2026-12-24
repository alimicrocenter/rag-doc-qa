package com.ragdocqa.backend.service;

import java.util.List;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import lombok.extern.slf4j.Slf4j;

// Turns a follow-up like "tell me more" into a question that works on its own,
// so vector search finds the right chunks. Used only for the search, not for the answer.
@Service
@Slf4j
public class QueryRewriter {

    private static final String SYSTEM_PROMPT = """
    You rewrite the user's latest question so it can be understood without the conversation.
    Rules:
    - Use the conversation only to replace words like "it", "that", "the second one" or "tell me more" with what they refer to.
    - Keep the meaning and the language of the question.
    - If the question is already clear on its own, return it unchanged.
    - Do not answer the question. Reply with one question only, without quotes or explanations.
    """;

    private static final String USER_TEMPLATE = """
    CONVERSATION:
    {conversation}

    LATEST QUESTION: {question}

    REWRITTEN QUESTION:
    """;

    private static final int MAX_LENGTH = 300;

    private final ChatClient chatClient;
    private final boolean enabled;

    public QueryRewriter(ChatClient.Builder builder, @Value("${app.chat.rewrite-follow-ups}") boolean enabled) {
        this.chatClient = builder
                .defaultSystem(SYSTEM_PROMPT)
                .defaultOptions(ChatOptions.builder().temperature(0.0).maxTokens(100))
                .build();
        this.enabled = enabled;
    }

    public String rewrite(List<Message> pastMessages, String question) {
        if (!enabled || pastMessages.isEmpty()) {
            return question;
        }

        long start = System.nanoTime();
        try {
            String reply = chatClient.prompt()
                    .user(u -> u.text(USER_TEMPLATE)
                            .param("conversation", transcript(pastMessages))
                            .param("question", question))
                    .call()
                    .content();

            String rewritten = clean(reply);
            if (rewritten.isEmpty() || rewritten.length() > MAX_LENGTH) {
                log.debug("Unusable rewrite, searching with the original question. Model said: {}", reply);
                return question;
            }

            log.debug("Search query: \"{}\" (rewritten from \"{}\" in {} ms)",
                    rewritten, question, (System.nanoTime() - start) / 1_000_000);
            return rewritten;
        } catch (RuntimeException e) {
            log.warn("Could not rewrite the question, searching with the original: {}", e.getMessage());
            return question;
        }
    }

    private static String transcript(List<Message> messages) {
        StringBuilder sb = new StringBuilder();
        for (Message m : messages) {
            String who = m.getMessageType() == MessageType.USER ? "User" : "Assistant";
            String text = m.getText() == null ? "" : m.getText().strip();
            sb.append(who).append(": ").append(text).append("\n");
        }
        return sb.toString().strip();
    }

    // Small models sometimes add a label or quotes: keep the first line, drop those.
    private static String clean(String reply) {
        if (reply == null) {
            return "";
        }
        String firstLine = reply.strip().lines().findFirst().orElse("");
        return firstLine
                .replaceFirst("(?i)^rewritten question:\\s*", "")
                .replaceAll("^[\"'“”]+|[\"'“”]+$", "")
                .strip();
    }
}

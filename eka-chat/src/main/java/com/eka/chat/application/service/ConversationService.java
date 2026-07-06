package com.eka.chat.application.service;

import com.eka.chat.infrastructure.persistence.ConversationRepository;
import com.eka.chat.infrastructure.persistence.MessageRepository;
import com.eka.common.domain.model.Conversation;
import com.eka.common.domain.model.Message;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ConversationService {

    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;

    @Transactional
    public Conversation createConversation(UUID userId, String title) {
        return conversationRepository.save(Conversation.builder()
                .userId(userId)
                .title(title)
                .build());
    }

    @Transactional
    public Message addMessage(UUID conversationId, String role, String content,
                              String citations, Integer tokensUsed, Integer latencyMs) {
        return messageRepository.save(Message.builder()
                .conversationId(conversationId)
                .role(role)
                .content(content)
                .citations(citations)
                .tokensUsed(tokensUsed)
                .latencyMs(latencyMs)
                .build());
    }

    /**
     * Persist a full chat exchange (user message + assistant message + citations)
     * in a single transaction. Creates the conversation lazily on first exchange.
     * Returns the assistant {@link Message}.
     */
    @Transactional
    public Message persistChatExchange(UUID conversationId, UUID userId, String title,
                                        String userContent, String assistantContent,
                                        String citationsJson, Integer tokensUsed, Integer latencyMs) {
        if (!conversationRepository.existsById(conversationId)) {
            createConversation(userId, title);
        }
        addMessage(conversationId, "user", userContent, null, null, null);
        return addMessage(conversationId, "assistant", assistantContent,
                citationsJson, tokensUsed, latencyMs);
    }

    public List<Message> getMessages(UUID conversationId) {
        return messageRepository.findByConversationIdOrderByCreatedAtAsc(conversationId);
    }

    public Conversation getConversation(UUID conversationId) {
        return conversationRepository.findById(conversationId).orElse(null);
    }

    @Transactional
    public Conversation forkConversation(UUID originalId, int atMessageIndex, UUID userId) {
        List<Message> allMessages = messageRepository.findByConversationIdOrderByCreatedAtAsc(originalId);
        int bound = Math.min(atMessageIndex, allMessages.size());
        Conversation fork = createConversation(userId, "Fork of " + originalId);
        UUID forkId = fork.getId();
        for (int i = 0; i < bound; i++) {
            Message m = allMessages.get(i);
            messageRepository.save(Message.builder()
                    .conversationId(forkId)
                    .role(m.getRole())
                    .content(m.getContent())
                    .citations(m.getCitations())
                    .tokensUsed(m.getTokensUsed())
                    .latencyMs(m.getLatencyMs())
                    .build());
        }
        return fork;
    }

    public List<Conversation> listByUserId(UUID userId) {
        return conversationRepository.findByUserIdOrderByUpdatedAtDesc(userId);
    }

    public void deleteConversation(UUID id) {
        conversationRepository.deleteById(id);
    }
}

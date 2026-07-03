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

    public List<Message> getMessages(UUID conversationId) {
        return messageRepository.findByConversationIdOrderByCreatedAtAsc(conversationId);
    }

    public List<Conversation> listByUserId(UUID userId) {
        return conversationRepository.findByUserIdOrderByUpdatedAtDesc(userId);
    }

    public void deleteConversation(UUID id) {
        conversationRepository.deleteById(id);
    }
}

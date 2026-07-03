package com.eka.test.unit.chat;

import com.eka.chat.application.service.ConversationService;
import com.eka.chat.infrastructure.persistence.ConversationRepository;
import com.eka.chat.infrastructure.persistence.MessageRepository;
import com.eka.common.domain.model.Conversation;
import com.eka.common.domain.model.Message;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConversationServiceTest {

    @Mock ConversationRepository convRepo;
    @Mock MessageRepository msgRepo;

    @Test
    void createsConversation() {
        var service = new ConversationService(convRepo, msgRepo);
        var userId = UUID.randomUUID();
        when(convRepo.save(any())).thenAnswer(i -> {
            var c = i.getArgument(0, Conversation.class);
            return Conversation.builder().id(UUID.randomUUID()).userId(c.getUserId()).title(c.getTitle()).build();
        });
        var conv = service.createConversation(userId, "Test Chat");
        assertEquals("Test Chat", conv.getTitle());
        assertEquals(userId, conv.getUserId());
        verify(convRepo).save(any());
    }

    @Test
    void addMessagePersistsMessage() {
        var service = new ConversationService(convRepo, msgRepo);
        var convId = UUID.randomUUID();
        when(msgRepo.save(any())).thenAnswer(i -> {
            var m = i.getArgument(0, Message.class);
            return Message.builder().id(UUID.randomUUID())
                .conversationId(m.getConversationId()).role(m.getRole()).content(m.getContent()).build();
        });
        service.addMessage(convId, "user", "hello", null, null, null);
        verify(msgRepo).save(any());
    }

    @Test
    void getMessagesReturnsOrderedList() {
        var service = new ConversationService(convRepo, msgRepo);
        var convId = UUID.randomUUID();
        when(msgRepo.findByConversationIdOrderByCreatedAtAsc(convId))
            .thenReturn(List.of(
                Message.builder().id(UUID.randomUUID()).conversationId(convId).role("user").content("hi").build(),
                Message.builder().id(UUID.randomUUID()).conversationId(convId).role("assistant").content("hello").build()
            ));
        var messages = service.getMessages(convId);
        assertEquals(2, messages.size());
    }

    @Test
    void listByUserIdReturnsConversations() {
        var service = new ConversationService(convRepo, msgRepo);
        var userId = UUID.randomUUID();
        when(convRepo.findByUserIdOrderByUpdatedAtDesc(userId))
            .thenReturn(List.of(
                Conversation.builder().id(UUID.randomUUID()).userId(userId).title("C1").build(),
                Conversation.builder().id(UUID.randomUUID()).userId(userId).title("C2").build()
            ));
        assertEquals(2, service.listByUserId(userId).size());
    }

    @Test
    void deleteConversationCallsRepo() {
        var service = new ConversationService(convRepo, msgRepo);
        var id = UUID.randomUUID();
        service.deleteConversation(id);
        verify(convRepo).deleteById(id);
    }
}

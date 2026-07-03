package com.eka.test.unit.chat;

import com.eka.chat.application.service.ConversationCacheService;
import com.eka.chat.infrastructure.persistence.MessageRepository;
import com.eka.common.domain.model.Message;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.ListOperations;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConversationCacheServiceTest {

    @Mock StringRedisTemplate redisTemplate;
    @Mock MessageRepository messageRepository;
    @Mock ListOperations<String, String> listOps;

    private ConversationCacheService service;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final UUID convId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        when(redisTemplate.opsForList()).thenReturn(listOps);
        service = new ConversationCacheService(redisTemplate, messageRepository, objectMapper, new SimpleMeterRegistry());
        service.init();
    }

    @Test
    void returnsCachedHistory() throws Exception {
        Message msg = Message.builder().role("user").content("hi").build();
        String json = objectMapper.writeValueAsString(msg);
        when(listOps.range(anyString(), anyLong(), anyLong())).thenReturn(List.of(json));
        when(redisTemplate.expire(anyString(), any())).thenReturn(true);

        List<Message> history = service.getHistory(convId);
        assertFalse(history.isEmpty());
        assertEquals("user", history.getFirst().getRole());
    }

    @Test
    void loadsFromDbOnCacheMiss() {
        when(listOps.range(anyString(), anyLong(), anyLong())).thenReturn(List.of());
        Message msg = Message.builder().role("assistant").content("answer").build();
        when(messageRepository.findByConversationIdOrderByCreatedAtAsc(convId)).thenReturn(List.of(msg));

        List<Message> history = service.getHistory(convId);
        assertFalse(history.isEmpty());
        assertEquals("assistant", history.getFirst().getRole());
    }

    @Test
    void returnsEmptyForUnknownConversation() {
        when(listOps.range(anyString(), anyLong(), anyLong())).thenReturn(List.of());
        when(messageRepository.findByConversationIdOrderByCreatedAtAsc(convId)).thenReturn(List.of());

        assertTrue(service.getHistory(convId).isEmpty());
    }

    @Test
    void addsMessageToRedis() {
        when(listOps.rightPush(anyString(), anyString())).thenReturn(1L);
        Message msg = Message.builder().role("user").content("hello").build();
        service.addMessage(convId, msg);
        verify(listOps).rightPush(anyString(), anyString());
        verify(listOps).trim(anyString(), eq(0L), eq(19L));
    }
}

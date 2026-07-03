package com.eka.test.unit.chat;

import com.eka.chat.application.service.ConversationCacheService;
import com.eka.chat.infrastructure.persistence.MessageRepository;
import com.eka.common.domain.model.Message;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.ListOperations;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConversationCacheServiceEdgeTest {
    @Mock StringRedisTemplate redisTemplate;
    @Mock MessageRepository messageRepository;
    @Mock ListOperations<String, String> listOps;

    @Test void serializationErrorThrowsRuntime() {
        when(redisTemplate.opsForList()).thenReturn(listOps);
        when(listOps.range(anyString(), anyLong(), anyLong())).thenReturn(List.of("not-valid-json"));
        var svc = new ConversationCacheService(redisTemplate, messageRepository, new ObjectMapper(), new SimpleMeterRegistry());
        svc.init();
        assertThrows(RuntimeException.class, () -> svc.getHistory(UUID.randomUUID()));
    }

    @Test void getHistoryWithDbLoadReturnsMessages() {
        when(redisTemplate.opsForList()).thenReturn(listOps);
        when(listOps.range(anyString(), anyLong(), anyLong())).thenReturn(List.of());
        when(messageRepository.findByConversationIdOrderByCreatedAtAsc(any())).thenReturn(List.of(Message.builder().role("user").content("hi").build()));
        var svc = new ConversationCacheService(redisTemplate, messageRepository, new ObjectMapper(), new SimpleMeterRegistry());
        svc.init();
        assertFalse(svc.getHistory(UUID.randomUUID()).isEmpty());
    }
}

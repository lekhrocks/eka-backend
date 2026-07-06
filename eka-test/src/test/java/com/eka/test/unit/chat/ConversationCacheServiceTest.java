package com.eka.test.unit.chat;

import com.eka.chat.application.service.ConversationCacheService;
import com.eka.chat.infrastructure.persistence.MessageRepository;
import com.eka.common.domain.model.Message;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.ListOperations;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.data.redis.core.ReactiveListOperations;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConversationCacheServiceTest {

    @Mock ReactiveRedisTemplate<String, String> redisTemplate;
    @Mock ReactiveListOperations<String, String> listOps;
    @Mock MessageRepository messageRepository;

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
        when(listOps.range(anyString(), anyLong(), anyLong())).thenReturn(Flux.just(json));
        when(redisTemplate.expire(anyString(), any())).thenReturn(Mono.just(true));

        StepVerifier.create(service.getHistory(convId))
                .assertNext(history -> {
                    assert !history.isEmpty();
                    assert "user".equals(history.getFirst().getRole());
                })
                .verifyComplete();
    }

    @Test
    void loadsFromDbOnCacheMiss() {
        when(listOps.range(anyString(), anyLong(), anyLong())).thenReturn(Flux.empty());
        Message msg = Message.builder().role("assistant").content("answer").build();
        when(messageRepository.findByConversationIdOrderByCreatedAtAsc(convId)).thenReturn(List.of(msg));
        when(listOps.rightPushAll(anyString(), any(String[].class))).thenReturn(Mono.just(1L));
        when(redisTemplate.expire(anyString(), any())).thenReturn(Mono.just(true));

        StepVerifier.create(service.getHistory(convId))
                .assertNext(history -> {
                    assert !history.isEmpty();
                    assert "assistant".equals(history.getFirst().getRole());
                })
                .verifyComplete();
    }

    @Test
    void returnsEmptyForUnknownConversation() {
        when(listOps.range(anyString(), anyLong(), anyLong())).thenReturn(Flux.empty());
        when(messageRepository.findByConversationIdOrderByCreatedAtAsc(convId)).thenReturn(List.of());

        StepVerifier.create(service.getHistory(convId))
                .assertNext(List::isEmpty)
                .verifyComplete();
    }

    @Test
    void addsMessageToRedis() {
        when(listOps.rightPush(anyString(), anyString())).thenReturn(Mono.just(1L));
        when(listOps.trim(anyString(), anyLong(), anyLong())).thenReturn(Mono.empty());
        when(redisTemplate.expire(anyString(), any())).thenReturn(Mono.just(true));

        Message msg = Message.builder().role("user").content("hello").build();
        StepVerifier.create(service.addMessage(convId, msg)).verifyComplete();
    }
}

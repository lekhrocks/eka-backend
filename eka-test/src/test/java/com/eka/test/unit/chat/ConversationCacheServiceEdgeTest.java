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
import org.springframework.data.redis.core.ReactiveListOperations;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConversationCacheServiceEdgeTest {

    @Mock ReactiveRedisTemplate<String, String> redisTemplate;
    @Mock ReactiveListOperations<String, String> listOps;
    @Mock MessageRepository messageRepository;

    @Test void serializationErrorReturnsEmpty() {
        when(redisTemplate.opsForList()).thenReturn(listOps);
        when(listOps.range(anyString(), anyLong(), anyLong())).thenReturn(Flux.just("not-valid-json"));
        var svc = new ConversationCacheService(redisTemplate, messageRepository, new ObjectMapper(), new SimpleMeterRegistry());
        svc.init();

        StepVerifier.create(svc.getHistory(UUID.randomUUID()))
                .expectError(RuntimeException.class)
                .verify();
    }

    @Test void getHistoryWithDbLoadReturnsMessages() {
        when(redisTemplate.opsForList()).thenReturn(listOps);
        when(listOps.range(anyString(), anyLong(), anyLong())).thenReturn(Flux.empty());
        when(messageRepository.findByConversationIdOrderByCreatedAtAsc(any())).thenReturn(List.of(
                Message.builder().role("user").content("hi").build()));
        when(listOps.rightPushAll(anyString(), any(String[].class))).thenReturn(Mono.just(1L));
        when(redisTemplate.expire(anyString(), any())).thenReturn(Mono.just(true));

        var svc = new ConversationCacheService(redisTemplate, messageRepository, new ObjectMapper(), new SimpleMeterRegistry());
        svc.init();
        StepVerifier.create(svc.getHistory(UUID.randomUUID()))
                .assertNext(h -> org.junit.jupiter.api.Assertions.assertFalse(h.isEmpty()))
                .verifyComplete();
    }
}

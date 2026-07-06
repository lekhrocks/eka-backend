package com.eka.chat.application.service;

import com.eka.chat.infrastructure.persistence.MessageRepository;
import com.eka.common.domain.model.Message;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ConversationCacheService {

    private static final String KEY_PREFIX = "chat:";
    private static final String HISTORY_SUFFIX = ":history";
    private static final Duration TTL = Duration.ofHours(1);
    private static final int MAX_HISTORY = 20;

    private final ReactiveRedisTemplate<String, String> redisTemplate;
    private final MessageRepository messageRepository;
    private final ObjectMapper objectMapper;
    private final MeterRegistry meterRegistry;

    private Counter cacheHits;
    private Counter cacheMisses;

    @PostConstruct
    public void init() {
        cacheHits = Counter.builder("eka.cache.conversation.hits").register(meterRegistry);
        cacheMisses = Counter.builder("eka.cache.conversation.misses").register(meterRegistry);
    }

    public Mono<List<Message>> getHistory(UUID conversationId) {
        String key = KEY_PREFIX + conversationId + HISTORY_SUFFIX;
        return redisTemplate.opsForList().range(key, 0, MAX_HISTORY - 1)
                .collectList()
                .filter(l -> !l.isEmpty())
                .flatMap(cached -> {
                    cacheHits.increment();
                    return redisTemplate.expire(key, TTL).thenReturn(
                            cached.stream().map(this::deserialize).toList());
                })
                .switchIfEmpty(Mono.defer(() -> {
                    cacheMisses.increment();
                    List<Message> messages = messageRepository
                            .findByConversationIdOrderByCreatedAtAsc(conversationId);
                    if (messages.isEmpty()) return Mono.just(Collections.emptyList());
                    var recent = messages.size() > MAX_HISTORY
                            ? messages.subList(messages.size() - MAX_HISTORY, messages.size())
                            : messages;
                    return redisTemplate.opsForList()
                            .rightPushAll(key, recent.stream().map(this::serialize).toArray(String[]::new))
                            .then(redisTemplate.expire(key, TTL))
                            .thenReturn(recent);
                }));
    }

    public Mono<Void> addMessage(UUID conversationId, Message message) {
        String key = KEY_PREFIX + conversationId + HISTORY_SUFFIX;
        return redisTemplate.opsForList().rightPush(key, serialize(message))
                .then(redisTemplate.opsForList().trim(key, 0, MAX_HISTORY - 1))
                .then(redisTemplate.expire(key, TTL))
                .then();
    }

    private String serialize(Message msg) {
        try {
            return objectMapper.writeValueAsString(msg);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Failed to serialize message", e);
        }
    }

    private Message deserialize(String json) {
        try {
            return objectMapper.readValue(json, Message.class);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Failed to deserialize message", e);
        }
    }
}

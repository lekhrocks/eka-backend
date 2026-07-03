package com.eka.chat.application.service;

import com.eka.chat.infrastructure.persistence.PromptTemplateRepository;
import com.eka.common.domain.model.PromptTemplate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PromptTemplateService {

    private static final String CACHE_PREFIX = "prompt:";
    private static final Duration CACHE_TTL = Duration.ofHours(1);

    private final PromptTemplateRepository repository;
    private final StringRedisTemplate redisTemplate;

    public Optional<String> getTemplate(String name) {
        String cacheKey = CACHE_PREFIX + name;
        String cached = redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            redisTemplate.expire(cacheKey, CACHE_TTL);
            return Optional.of(cached);
        }
        Optional<PromptTemplate> template = repository.findByNameAndActiveTrue(name);
        if (template.isPresent()) {
            redisTemplate.opsForValue().set(cacheKey, template.get().getTemplate(), CACHE_TTL);
            return Optional.of(template.get().getTemplate());
        }
        return Optional.empty();
    }

    public List<PromptTemplate> listAll() {
        return repository.findAll();
    }

    public PromptTemplate create(PromptTemplate template) {
        template.setVersion(1);
        template.setActive(true);
        return repository.save(template);
    }

    public PromptTemplate update(UUID id, PromptTemplate updated) {
        PromptTemplate existing = repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Template not found: " + id));
        existing.setTemplate(updated.getTemplate());
        existing.setName(updated.getName());
        existing.setIntent(updated.getIntent());
        existing.setVersion(existing.getVersion() + 1);
        existing.setActive(updated.isActive());
        redisTemplate.delete(CACHE_PREFIX + existing.getName());
        return repository.save(existing);
    }

    public void deactivate(UUID id) {
        PromptTemplate existing = repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Template not found: " + id));
        existing.setActive(false);
        redisTemplate.delete(CACHE_PREFIX + existing.getName());
        repository.save(existing);
    }
}

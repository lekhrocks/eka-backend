package com.eka.test.unit.chat;

import com.eka.chat.application.service.PromptTemplateService;
import com.eka.chat.infrastructure.persistence.PromptTemplateRepository;
import com.eka.common.domain.model.PromptTemplate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PromptTemplateServiceTest {

    @Mock(strictness = Mock.Strictness.LENIENT) PromptTemplateRepository repository;
    @Mock(strictness = Mock.Strictness.LENIENT) StringRedisTemplate redisTemplate;
    @Mock(strictness = Mock.Strictness.LENIENT) ValueOperations<String, String> ops;

    @Test
    void getTemplateCacheHit() {
        when(redisTemplate.opsForValue()).thenReturn(ops);
        when(ops.get("prompt:code_query")).thenReturn("cached template");
        var service = new PromptTemplateService(repository, redisTemplate);
        assertTrue(service.getTemplate("code_query").isPresent());
        verify(repository, never()).findByNameAndActiveTrue(any());
    }

    @Test
    void getTemplateCacheMissLoadsFromDb() {
        when(redisTemplate.opsForValue()).thenReturn(ops);
        when(ops.get("prompt:code_query")).thenReturn(null);
        var dbTemplate = PromptTemplate.builder().id(UUID.randomUUID()).name("code_query").template("db template").build();
        when(repository.findByNameAndActiveTrue("code_query")).thenReturn(Optional.of(dbTemplate));
        var service = new PromptTemplateService(repository, redisTemplate);
        assertTrue(service.getTemplate("code_query").isPresent());
    }

    @Test
    void getTemplateNotFoundReturnsEmpty() {
        when(redisTemplate.opsForValue()).thenReturn(ops);
        when(ops.get("prompt:unknown")).thenReturn(null);
        when(repository.findByNameAndActiveTrue("unknown")).thenReturn(Optional.empty());
        var service = new PromptTemplateService(repository, redisTemplate);
        assertTrue(service.getTemplate("unknown").isEmpty());
    }

    @Test
    void listAllDelegatesToRepo() {
        when(repository.findAll()).thenReturn(List.of(
            PromptTemplate.builder().id(UUID.randomUUID()).name("t1").build(),
            PromptTemplate.builder().id(UUID.randomUUID()).name("t2").build()
        ));
        var service = new PromptTemplateService(repository, redisTemplate);
        assertEquals(2, service.listAll().size());
    }

    @Test
    void createSetsDefaultsAndSaves() {
        var input = PromptTemplate.builder().name("new_tmpl").template("content").build();
        when(repository.save(any())).thenAnswer(i -> {
            var saved = i.getArgument(0, PromptTemplate.class);
            return PromptTemplate.builder().id(UUID.randomUUID()).name(saved.getName())
                    .template(saved.getTemplate()).version(1).active(true).build();
        });
        var service = new PromptTemplateService(repository, redisTemplate);
        var result = service.create(input);
        assertEquals(1, result.getVersion());
        assertTrue(result.isActive());
    }

    @Test
    void updateBumpsVersionAndEvictsCache() {
        when(redisTemplate.opsForValue()).thenReturn(ops);
        var existing = PromptTemplate.builder().id(UUID.randomUUID()).name("t").template("old").version(2).active(true).build();
        when(repository.findById(existing.getId())).thenReturn(Optional.of(existing));
        when(repository.save(any())).thenAnswer(i -> i.getArgument(0));
        var service = new PromptTemplateService(repository, redisTemplate);
        var result = service.update(existing.getId(), PromptTemplate.builder().name("t").template("new").active(true).build());
        assertEquals(3, result.getVersion());
        verify(redisTemplate).delete("prompt:t");
    }

    @Test
    void updateNotFoundThrows() {
        var id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());
        var service = new PromptTemplateService(repository, redisTemplate);
        assertThrows(IllegalArgumentException.class, () -> service.update(id, PromptTemplate.builder().build()));
    }

    @Test
    void deactivateSetsActiveFalseAndEvictsCache() {
        when(redisTemplate.opsForValue()).thenReturn(ops);
        var existing = PromptTemplate.builder().id(UUID.randomUUID()).name("t").template("c").active(true).build();
        when(repository.findById(existing.getId())).thenReturn(Optional.of(existing));
        when(repository.save(any())).thenAnswer(i -> i.getArgument(0));
        var service = new PromptTemplateService(repository, redisTemplate);
        service.deactivate(existing.getId());
        assertFalse(existing.isActive());
        verify(redisTemplate).delete("prompt:t");
    }
}

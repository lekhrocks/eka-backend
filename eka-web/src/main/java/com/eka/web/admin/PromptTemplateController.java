package com.eka.web.admin;

import com.eka.chat.application.service.PromptTemplateService;
import com.eka.common.domain.model.PromptTemplate;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/prompt-templates")
@RequiredArgsConstructor
public class PromptTemplateController {

    private final PromptTemplateService promptTemplateService;

    @GetMapping
    public List<PromptTemplate> list() {
        return promptTemplateService.listAll();
    }

    @PostMapping
    public PromptTemplate create(@RequestBody PromptTemplate template) {
        return promptTemplateService.create(template);
    }

    @PutMapping("/{id}")
    public PromptTemplate update(@PathVariable UUID id, @RequestBody PromptTemplate template) {
        return promptTemplateService.update(id, template);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable UUID id) {
        promptTemplateService.deactivate(id);
    }
}

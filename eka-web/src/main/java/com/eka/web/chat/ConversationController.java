package com.eka.web.chat;

import com.eka.chat.application.service.ConversationService;
import com.eka.common.domain.model.Conversation;
import com.eka.common.domain.model.Message;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/conversations")
@RequiredArgsConstructor
public class ConversationController {

    private final ConversationService conversationService;

    @GetMapping
    public List<Conversation> list(Principal principal) {
        return conversationService.listByUserId(UUID.fromString(principal.getName()));
    }

    @GetMapping("/{id}")
    public List<Message> get(@PathVariable UUID id) {
        return conversationService.getMessages(id);
    }

    @PostMapping("/{id}/fork")
    public Conversation fork(@PathVariable UUID id,
                             @RequestParam(defaultValue = "0") int atMessageIndex,
                             Principal principal) {
        return conversationService.forkConversation(id, atMessageIndex,
                UUID.fromString(principal.getName()));
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable UUID id) {
        conversationService.deleteConversation(id);
    }
}

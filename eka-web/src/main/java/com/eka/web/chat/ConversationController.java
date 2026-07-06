package com.eka.web.chat;

import com.eka.chat.application.service.ConversationService;
import com.eka.common.domain.model.Conversation;
import com.eka.common.domain.model.Message;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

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
    public List<Message> get(@PathVariable UUID id, Principal principal) {
        verifyOwnership(id, principal);
        return conversationService.getMessages(id);
    }

    @PostMapping("/{id}/fork")
    public Conversation fork(@PathVariable UUID id,
                             @RequestParam(defaultValue = "0") int atMessageIndex,
                             Principal principal) {
        if (atMessageIndex < 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "atMessageIndex must be >= 0");
        verifyOwnership(id, principal);
        return conversationService.forkConversation(id, atMessageIndex,
                UUID.fromString(principal.getName()));
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable UUID id, Principal principal) {
        verifyOwnership(id, principal);
        conversationService.deleteConversation(id);
    }

    private void verifyOwnership(UUID conversationId, Principal principal) {
        var conv = conversationService.getConversation(conversationId);
        if (conv == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Conversation not found");
        if (!conv.getUserId().equals(UUID.fromString(principal.getName()))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized to access this conversation");
        }
    }
}

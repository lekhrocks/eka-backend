package com.eka.web.chat;

import com.eka.chat.application.service.ChatService;
import com.eka.common.application.dto.ChatRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

import java.security.Principal;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;

    @PostMapping(value = "/chat", produces = org.springframework.http.MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> chat(@RequestBody @Valid ChatRequest request, Principal principal) {
        // Security chain guarantees an authenticated principal here (chat/** requires DEVELOPER+).
        // Fail closed rather than fallback to an anonymous user that could stream LLM tokens.
        if (principal == null || principal.getName() == null) {
            return Flux.error(new IllegalStateException("Unauthenticated chat request"));
        }
        return chatService.streamTokens(request, principal.getName());
    }
}

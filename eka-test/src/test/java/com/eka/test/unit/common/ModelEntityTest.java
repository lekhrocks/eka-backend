package com.eka.test.unit.common;

import com.eka.common.domain.enums.IngestionStatus;
import com.eka.common.domain.enums.Intent;
import com.eka.common.domain.enums.Role;
import com.eka.common.domain.enums.SourceType;
import com.eka.common.domain.model.Conversation;
import com.eka.common.domain.model.Document;
import com.eka.common.domain.model.DocumentChunk;
import com.eka.common.domain.model.FailedJob;
import com.eka.common.domain.model.Feedback;
import com.eka.common.domain.model.Message;
import com.eka.common.domain.model.PromptTemplate;
import com.eka.common.domain.model.Source;
import com.eka.common.domain.model.SourceTeam;
import com.eka.common.domain.model.User;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class ModelEntityTest {

    @Test void userAllFields() {
        var id = UUID.randomUUID();
        var u = User.builder().id(id).email("a@b.com").name("Alice").role(Role.ADMIN).provider("google").teamName("platform").createdAt(Instant.now()).build();
        assertEquals(id, u.getId()); assertEquals(Role.ADMIN, u.getRole());
    }

    @Test void conversationBuilder() {
        var c = Conversation.builder().id(UUID.randomUUID()).userId(UUID.randomUUID()).title("Chat").build();
        assertEquals("Chat", c.getTitle());
    }

    @Test void documentBuilder() {
        var d = Document.builder().id(UUID.randomUUID()).title("doc.md").contentHash("abc").ingestionStatus(IngestionStatus.DONE).repository("myrepo").build();
        assertEquals("doc.md", d.getTitle()); assertEquals(IngestionStatus.DONE, d.getIngestionStatus());
    }

    @Test void documentChunkBuilder() {
        var c = DocumentChunk.builder().id(UUID.randomUUID()).content("chunk").embedding(new float[]{0.1f}).chunkIndex(0).language("java").build();
        assertEquals("chunk", c.getContent()); assertEquals("java", c.getLanguage());
    }

    @Test void messageBuilder() {
        var m = Message.builder().id(UUID.randomUUID()).role("user").content("hello").tokensUsed(50).build();
        assertEquals("user", m.getRole()); assertEquals(50, m.getTokensUsed());
    }

    @Test void feedbackBuilder() {
        var f = Feedback.builder().id(UUID.randomUUID()).rating(4).comment("good").build();
        assertEquals(4, f.getRating());
    }

    @Test void promptTemplateBuilder() {
        var p = PromptTemplate.builder().name("code_query").intent(Intent.CODE_QUERY.name()).template("template").version(2).active(false).build();
        assertEquals("code_query", p.getName()); assertFalse(p.isActive());
    }

    @Test void sourceBuilder() {
        var s = Source.builder().name("My Repo").type(SourceType.GITHUB).url("https://github.com/org/repo").build();
        assertEquals(SourceType.GITHUB, s.getType());
    }

    @Test void failedJobBuilder() {
        var f = FailedJob.builder().id(UUID.randomUUID()).eventJson("{}").error("timeout").retryCount(3).build();
        assertEquals("timeout", f.getError()); assertEquals(3, f.getRetryCount());
    }

    @Test void sourceTeamBuilder() {
        var st = SourceTeam.builder().teamName("platform").build();
        assertEquals("platform", st.getTeamName());
    }

    @Test void enumsHaveExpectedValues() {
        assertEquals(3, Role.values().length); assertEquals(7, SourceType.values().length);
        assertEquals(6, Intent.values().length); assertEquals(4, IngestionStatus.values().length);
    }
}

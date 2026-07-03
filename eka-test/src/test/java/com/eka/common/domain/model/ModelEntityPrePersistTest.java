package com.eka.common.domain.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class ModelEntityPrePersistTest {

    @Test void documentDefaults() { Document d = Document.builder().build(); d.onCreate(); assertNotNull(d.getCreatedAt()); assertEquals(com.eka.common.domain.enums.IngestionStatus.PENDING, d.getIngestionStatus()); }
    @Test void documentKeepsExisting() { var now = java.time.Instant.now(); Document d = Document.builder().createdAt(now).ingestionStatus(com.eka.common.domain.enums.IngestionStatus.DONE).build(); d.onCreate(); assertEquals(now, d.getCreatedAt()); }
    @Test void conversationDefaults() { Conversation c = Conversation.builder().build(); c.onCreate(); assertNotNull(c.getCreatedAt()); assertNotNull(c.getUpdatedAt()); }
    @Test void conversationOnUpdate() { Conversation c = Conversation.builder().build(); c.onUpdate(); assertNotNull(c.getUpdatedAt()); }
    @Test void userDefaults() { User u = User.builder().build(); u.onCreate(); assertNotNull(u.getCreatedAt()); assertEquals(com.eka.common.domain.enums.Role.DEVELOPER, u.getRole()); }
    @Test void documentChunkDefaults() { DocumentChunk dc = DocumentChunk.builder().build(); dc.onCreate(); assertNotNull(dc.getCreatedAt()); }
    @Test void failedJobDefaults() { FailedJob fj = FailedJob.builder().build(); fj.onCreate(); assertNotNull(fj.getCreatedAt()); }
    @Test void feedbackDefaults() { Feedback fb = Feedback.builder().build(); fb.onCreate(); assertNotNull(fb.getCreatedAt()); }
    @Test void messageDefaults() { Message m = Message.builder().build(); m.onCreate(); assertNotNull(m.getCreatedAt()); }
    @Test void promptTemplateDefaults() { PromptTemplate pt = PromptTemplate.builder().build(); pt.onCreate(); assertNotNull(pt.getCreatedAt()); }
    @Test void sourceDefaults() { Source s = Source.builder().build(); s.onCreate(); assertNotNull(s.getCreatedAt()); }
    @Test void sourceTeamDefaults() { SourceTeam st = SourceTeam.builder().build(); st.onCreate(); assertNotNull(st.getCreatedAt()); }
}

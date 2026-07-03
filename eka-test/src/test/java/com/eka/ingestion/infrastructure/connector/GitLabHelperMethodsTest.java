package com.eka.ingestion.infrastructure.connector;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GitLabHelperMethodsTest {
    private final GitLabConnector connector = new GitLabConnector(null);

    @Test void isAllowed() throws Exception {
        Method m = GitLabConnector.class.getDeclaredMethod("isAllowed", String.class); m.setAccessible(true);
        assertTrue((boolean) m.invoke(connector, "file.java"));
        assertFalse((boolean) m.invoke(connector, "file.rb"));
    }

    @Test void extension() throws Exception {
        Method m = GitLabConnector.class.getDeclaredMethod("extension", String.class); m.setAccessible(true);
        assertEquals(".java", m.invoke(connector, "Test.java"));
    }
}

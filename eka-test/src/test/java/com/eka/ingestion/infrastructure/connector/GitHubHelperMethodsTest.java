package com.eka.ingestion.infrastructure.connector;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GitHubHelperMethodsTest {
    private final GitHubConnector connector = new GitHubConnector(null);

    @Test void isAllowedAcceptsJava() throws Exception {
        Method m = GitHubConnector.class.getDeclaredMethod("isAllowed", String.class); m.setAccessible(true);
        assertTrue((boolean) m.invoke(connector, "file.java"));
        assertTrue((boolean) m.invoke(connector, "file.py"));
        assertTrue((boolean) m.invoke(connector, "file.ts"));
        assertFalse((boolean) m.invoke(connector, "file.rb"));
        assertFalse((boolean) m.invoke(connector, "Makefile"));
    }

    @Test void extensionExtractsCorrectly() throws Exception {
        Method m = GitHubConnector.class.getDeclaredMethod("extension", String.class); m.setAccessible(true);
        assertEquals(".java", m.invoke(connector, "HelloWorld.java"));
        assertEquals("", m.invoke(connector, "Makefile"));
    }
}

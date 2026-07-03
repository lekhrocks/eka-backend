package com.eka.ingestion.infrastructure.connector;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GitHubConnectorConfigTest {
    @Test void parseConfigReturnsEmptyForNull() throws Exception {
        var c = new GitHubConnector(new ObjectMapper());
        Method m = GitHubConnector.class.getDeclaredMethod("parseConfig", String.class); m.setAccessible(true);
        @SuppressWarnings("unchecked") var r = (java.util.Map<String,String>) m.invoke(c, new Object[]{null});
        assertTrue(r.isEmpty());
    }

    @Test void parseConfigReturnsEmptyForBadJson() throws Exception {
        var c = new GitHubConnector(new ObjectMapper());
        Method m = GitHubConnector.class.getDeclaredMethod("parseConfig", String.class); m.setAccessible(true);
        @SuppressWarnings("unchecked") var r = (java.util.Map<String,String>) m.invoke(c, "bad");
        assertTrue(r.isEmpty());
    }

    @Test void parseConfigParsesValidJson() throws Exception {
        var c = new GitHubConnector(new ObjectMapper());
        Method m = GitHubConnector.class.getDeclaredMethod("parseConfig", String.class); m.setAccessible(true);
        @SuppressWarnings("unchecked") var r = (java.util.Map<String,String>) m.invoke(c, "{\"repository\":\"org/repo\"}");
        assertEquals("org/repo", r.get("repository"));
    }
}

package com.eka.ingestion.infrastructure.connector;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertTrue;

class JiraConnectorHelperTest {
    @Test void parseConfigReturnsEmptyForNull() throws Exception {
        var c = new JiraConnector(new ObjectMapper());
        Method m = JiraConnector.class.getDeclaredMethod("parseConfig", String.class); m.setAccessible(true);
        @SuppressWarnings("unchecked") var r = (java.util.Map<String,String>) m.invoke(c, new Object[]{null});
        assertTrue(r.isEmpty());
    }

    @Test void parseConfigReturnsEmptyForBadJson() throws Exception {
        var c = new JiraConnector(new ObjectMapper());
        Method m = JiraConnector.class.getDeclaredMethod("parseConfig", String.class); m.setAccessible(true);
        @SuppressWarnings("unchecked") var r = (java.util.Map<String,String>) m.invoke(c, "bad");
        assertTrue(r.isEmpty());
    }
}

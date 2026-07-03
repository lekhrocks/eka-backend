package com.eka.ingestion.infrastructure.connector;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertTrue;

class WebConnectorHelperTest {
    private final WebConnector connector = new WebConnector(new ObjectMapper());

    @Test void parseConfigReturnsEmptyForNull() throws Exception {
        Method m = WebConnector.class.getDeclaredMethod("parseConfig", String.class); m.setAccessible(true);
        @SuppressWarnings("unchecked") var r = (java.util.Map<String,String>) m.invoke(connector, new Object[]{null});
        assertTrue(r.isEmpty());
    }

    @Test void parseConfigReturnsEmptyForBadJson() throws Exception {
        Method m = WebConnector.class.getDeclaredMethod("parseConfig", String.class); m.setAccessible(true);
        @SuppressWarnings("unchecked") var r = (java.util.Map<String,String>) m.invoke(connector, "bad");
        assertTrue(r.isEmpty());
    }
}

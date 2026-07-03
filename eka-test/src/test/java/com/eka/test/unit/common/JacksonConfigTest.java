package com.eka.test.unit.common;

import com.eka.common.config.JacksonConfig;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JacksonConfigTest {

    private final ObjectMapper mapper = new JacksonConfig().objectMapper();

    @Test void objectMapperSupportsJavaTime() throws Exception {
        var now = Instant.parse("2026-07-02T12:00:00Z");
        var json = mapper.writeValueAsString(now);
        assertNotNull(json);
        assertEquals(now, mapper.readValue(json, Instant.class));
    }

    @Test void vectorSerializerEncodesFloatArray() throws Exception {
        var json = mapper.writeValueAsString(new float[]{1.0f, 2.0f, 3.0f});
        assertTrue(json.startsWith("["));
        assertTrue(json.endsWith("]"));
    }
}

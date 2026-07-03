package com.eka.test.unit.common;

import com.eka.common.config.VectorSerializer;
import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonGenerator;
import org.junit.jupiter.api.Test;

import java.io.StringWriter;

import static org.junit.jupiter.api.Assertions.assertEquals;

class VectorSerializerTest {

    private final VectorSerializer serializer = new VectorSerializer();

    @Test
    void serializeShouldWriteFloatArrayAsJsonArray() throws Exception {
        float[] input = {1.5f, 2.0f, -3.7f, 0.0f};

        StringWriter sw = new StringWriter();
        JsonGenerator gen = new JsonFactory().createGenerator(sw);
        serializer.serialize(input, gen, null);
        gen.close();

        assertEquals("[1.5,2.0,-3.7,0.0]", sw.toString());
    }

    @Test
    void serializeEmptyArrayShouldWriteEmptyJsonArray() throws Exception {
        float[] input = {};

        StringWriter sw = new StringWriter();
        JsonGenerator gen = new JsonFactory().createGenerator(sw);
        serializer.serialize(input, gen, null);
        gen.close();

        assertEquals("[]", sw.toString());
    }
}

package com.eka.test.unit.ingestion;

import com.eka.ingestion.infrastructure.kafka.config.KafkaConfig;
import org.apache.kafka.clients.admin.NewTopic;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;

class KafkaConfigTest {

    private KafkaConfig config;

    @BeforeEach
    void setUp() {
        config = new KafkaConfig();
        ReflectionTestUtils.setField(config, "requestsTopic", "ingestion-requests");
        ReflectionTestUtils.setField(config, "statusTopic", "ingestion-status");
        ReflectionTestUtils.setField(config, "dlqTopic", "ingestion-dlq");
    }

    @Test
    void ingestionRequestsTopicShouldHaveCorrectName() {
        NewTopic topic = config.ingestionRequestsTopic();
        assertEquals("ingestion-requests", topic.name());
        assertEquals(6, topic.numPartitions());
    }

    @Test
    void ingestionStatusTopicShouldHaveCorrectName() {
        NewTopic topic = config.ingestionStatusTopic();
        assertEquals("ingestion-status", topic.name());
        assertEquals(1, topic.numPartitions());
    }

    @Test
    void ingestionDlqTopicShouldHaveCorrectName() {
        NewTopic topic = config.ingestionDlqTopic();
        assertEquals("ingestion-dlq", topic.name());
        assertEquals(1, topic.numPartitions());
    }
}

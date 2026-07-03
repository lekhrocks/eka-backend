package com.eka.test.unit.ingestion;

import com.eka.common.domain.enums.SourceType;
import com.eka.common.domain.model.Source;
import com.eka.ingestion.domain.port.Connector;
import com.eka.ingestion.infrastructure.connector.ConnectorFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConnectorFactoryTest {

    @Mock private Connector githubConnector;
    @Mock private Connector markdownConnector;

    @Test
    void getShouldReturnCorrectConnector() {
        when(githubConnector.supportedType()).thenReturn("GITHUB");
        when(markdownConnector.supportedType()).thenReturn("MARKDOWN");

        var factory = new ConnectorFactory(List.of(githubConnector, markdownConnector));

        var source = Source.builder().type(SourceType.GITHUB).build();
        assertSame(githubConnector, factory.get(source));
    }

    @Test
    void getWithUnknownTypeShouldThrow() {
        when(githubConnector.supportedType()).thenReturn("GITHUB");

        var factory = new ConnectorFactory(List.of(githubConnector));

        var source = Source.builder().type(SourceType.JIRA).build();
        assertThrows(IllegalArgumentException.class, () -> factory.get(source));
    }

    @Test
    void factoryWithEmptyListShouldThrowOnLookup() {
        var factory = new ConnectorFactory(List.of());

        var source = Source.builder().type(SourceType.PDF).build();
        assertThrows(IllegalArgumentException.class, () -> factory.get(source));
    }
}

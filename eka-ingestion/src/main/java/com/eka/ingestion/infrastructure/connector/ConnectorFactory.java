package com.eka.ingestion.infrastructure.connector;

import com.eka.common.domain.model.Source;
import com.eka.ingestion.domain.port.Connector;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class ConnectorFactory {

    private final Map<String, Connector> connectors;

    public ConnectorFactory(List<Connector> connectorList) {
        this.connectors = connectorList.stream()
                .collect(Collectors.toMap(Connector::supportedType, Function.identity()));
    }

    public Connector get(Source source) {
        String type = source.getType().name();
        Connector connector = connectors.get(type);
        if (connector == null) {
            throw new IllegalArgumentException("No connector for type: " + type);
        }
        return connector;
    }
}

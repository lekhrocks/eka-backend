package com.eka.ingestion.domain.port;

import com.eka.common.domain.model.Document;
import com.eka.common.domain.model.Source;

import java.util.List;

public interface Connector {
    List<Document> fetch(Source source);
    String supportedType();
}

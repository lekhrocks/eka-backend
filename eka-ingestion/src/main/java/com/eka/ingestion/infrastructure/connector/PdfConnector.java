package com.eka.ingestion.infrastructure.connector;

import com.eka.common.domain.enums.IngestionStatus;
import com.eka.common.domain.model.Document;
import com.eka.common.domain.model.Source;
import com.eka.ingestion.domain.port.Connector;
import lombok.extern.slf4j.Slf4j;
import org.apache.tika.exception.TikaException;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.parser.ParseContext;
import org.apache.tika.parser.pdf.PDFParser;
import org.apache.tika.sax.ToTextContentHandler;
import org.springframework.stereotype.Component;
import org.xml.sax.SAXException;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;

@Component
@Slf4j
public class PdfConnector implements Connector {

    @Override
    public List<Document> fetch(Source source) {
        String filePath = source.getUrl();
        if (filePath == null) return Collections.emptyList();

        try {
            String content = extractText(filePath);
            return List.of(Document.builder()
                    .sourceId(source.getId())
                    .title(Path.of(filePath).getFileName().toString())
                    .filePath(filePath)
                    .fileType("pdf")
                    .content(content)
                    .ingestionStatus(IngestionStatus.PENDING)
                    .build());
        } catch (Exception e) {
            log.error("Failed to parse PDF from source={}", source.getId(), e);
            return Collections.emptyList();
        }
    }

    @Override
    public String supportedType() {
        return "PDF";
    }

    private String extractText(String filePath) throws IOException, TikaException, SAXException {
        var parser = new PDFParser();
        var handler = new ToTextContentHandler();
        var metadata = new Metadata();

        try (InputStream stream = new FileInputStream(filePath)) {
            parser.parse(stream, handler, metadata, new ParseContext());
        }
        return handler.toString();
    }
}

package com.eka.ingestion.infrastructure.connector;

import com.eka.common.domain.model.Document;
import com.eka.common.domain.model.Source;
import com.eka.ingestion.domain.port.Connector;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.parser.OpenAPIV3Parser;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@Component
@Slf4j
public class SwaggerConnector implements Connector {

    @Override
    public List<Document> fetch(Source source) {
        String url = source.getUrl();
        if (url == null) {
            log.warn("No URL for Swagger source={}", source.getId());
            return Collections.emptyList();
        }
        try {
            OpenAPI openAPI = new OpenAPIV3Parser().read(url);
            if (openAPI == null) {
                log.warn("Failed to parse OpenAPI spec at {}", url);
                return Collections.emptyList();
            }
            List<Document> docs = new ArrayList<>();

            // Global info
            var info = openAPI.getInfo();
            docs.add(Document.builder()
                    .sourceId(source.getId())
                    .title(info != null ? info.getTitle() : "Untitled API")
                    .filePath(url)
                    .fileType("openapi")
                    .content(buildGlobalSpec(info, openAPI))
                    .build());

            // One doc per endpoint
            if (openAPI.getPaths() != null) {
                for (var pathEntry : openAPI.getPaths().entrySet()) {
                    String path = pathEntry.getKey();
                    PathItem item = pathEntry.getValue();
                    for (var methodOp : operations(item)) {
                        String method = methodOp.getKey();
                        Operation op = methodOp.getValue();
                        docs.add(Document.builder()
                                .sourceId(source.getId())
                                .title(op.getOperationId() + " - " + method.toUpperCase() + " " + path)
                                .filePath(url)
                                .fileType("openapi")
                                .apiName(op.getOperationId())
                                .content(buildEndpointDoc(method, path, op))
                                .build());
                    }
                }
            }
            return docs;
        } catch (Exception e) {
            log.error("Failed to parse Swagger spec from {}", url, e);
            return Collections.emptyList();
        }
    }

    @Override
    public String supportedType() {
        return "SWAGGER";
    }

    private String buildGlobalSpec(io.swagger.v3.oas.models.info.Info info, OpenAPI api) {
        StringBuilder sb = new StringBuilder();
        if (info != null) {
            sb.append("Title: ").append(info.getTitle()).append("\n");
            sb.append("Version: ").append(info.getVersion()).append("\n");
            sb.append("Description: ").append(info.getDescription()).append("\n");
        }
        if (api.getServers() != null) {
            sb.append("Servers:\n");
            api.getServers().forEach(s -> sb.append("  - ").append(s.getUrl()).append("\n"));
        }
        return sb.toString();
    }

    private String buildEndpointDoc(String method, String path, Operation op) {
        StringBuilder sb = new StringBuilder();
        sb.append("Endpoint: ").append(method.toUpperCase()).append(" ").append(path).append("\n");
        sb.append("OperationId: ").append(op.getOperationId()).append("\n");
        if (op.getSummary() != null) sb.append("Summary: ").append(op.getSummary()).append("\n");
        if (op.getDescription() != null) sb.append("Description: ").append(op.getDescription()).append("\n");
        if (op.getParameters() != null) {
            sb.append("Parameters:\n");
            for (Parameter p : op.getParameters()) {
                sb.append("  - ").append(p.getName()).append(" (").append(p.getIn()).append(")")
                        .append(p.getRequired() != null && p.getRequired() ? " required" : "").append("\n");
            }
        }
        if (op.getRequestBody() != null && op.getRequestBody().getContent() != null) {
            sb.append("Request body: ").append(contentTypes(op.getRequestBody().getContent())).append("\n");
        }
        if (op.getResponses() != null) {
            sb.append("Responses:\n");
            for (var r : op.getResponses().entrySet()) {
                sb.append("  ").append(r.getKey()).append(": ");
                ApiResponse resp = r.getValue();
                if (resp.getDescription() != null) sb.append(resp.getDescription());
                if (resp.getContent() != null) sb.append(" [").append(contentTypes(resp.getContent())).append("]");
                sb.append("\n");
            }
        }
        return sb.toString();
    }

    private String contentTypes(Content content) {
        return String.join(", ", content.keySet());
    }

    // ponytail: inline iteration over HTTP methods
    private List<Map.Entry<String, Operation>> operations(PathItem item) {
        List<Map.Entry<String, Operation>> ops = new ArrayList<>();
        if (item.getGet() != null) ops.add(Map.entry("get", item.getGet()));
        if (item.getPost() != null) ops.add(Map.entry("post", item.getPost()));
        if (item.getPut() != null) ops.add(Map.entry("put", item.getPut()));
        if (item.getDelete() != null) ops.add(Map.entry("delete", item.getDelete()));
        if (item.getPatch() != null) ops.add(Map.entry("patch", item.getPatch()));
        if (item.getHead() != null) ops.add(Map.entry("head", item.getHead()));
        if (item.getOptions() != null) ops.add(Map.entry("options", item.getOptions()));
        return ops;
    }
}

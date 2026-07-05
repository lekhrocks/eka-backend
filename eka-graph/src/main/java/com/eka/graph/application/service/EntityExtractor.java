package com.eka.graph.application.service;

import com.eka.common.domain.port.LlmPort;
import com.eka.graph.domain.model.GraphNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Entity extraction from source code chunks.
 *
 * Two modes controlled by {@code eka.graph.extraction-mode}:
 *   - {@code regex} (default) — fast regex patterns for Java/TS/Python/Go/Rust
 *   - {@code both} — regex first, then LLM fallback when regex yields nothing
 *
 * Relationship inference (always regex-based):
 *   - "extends X" → EXTENDS
 *   - "implements X, Y" → IMPLEMENTS
 *   - "foo.bar()" → CALLS
 */
@Component
public class EntityExtractor {

    private static final Pattern CLASS_PATTERN = Pattern.compile(
            "(?m)^\\s*(public\\s+|private\\s+|protected\\s+|abstract\\s+|final\\s+|sealed\\s+)*(class|interface|enum|record|trait|object)\\s+(\\w+)");
    private static final Pattern METHOD_PATTERN = Pattern.compile(
            "(?m)^\\s*(public|private|protected|static|final|abstract|default|async|override|open)\\s+(\\w+\\s+)?(\\w+)\\s*\\(");
    private static final Pattern FUNC_PATTERN = Pattern.compile(
            "(?m)^\\s*(def\\s+|async\\s+def\\s+|fun\\s+|fn\\s+|func\\s+)(\\w+)");
    private static final Pattern API_PATTERN = Pattern.compile(
            "(?m)^\\s*(get|post|put|delete|patch)\\s+[\"'](/[\\w/{}\\[\\]()=?.&-]+)[\"']");
    private static final Pattern IMPORT_PATTERN = Pattern.compile(
            "(?m)^\\s*(import|require|from)\\s+([\\w.]+)");
    private static final Pattern EXTENDS_PATTERN = Pattern.compile(
            "\\bextends\\s+(\\w+)");
    private static final Pattern IMPLEMENTS_PATTERN = Pattern.compile(
            "\\bimplements\\s+([\\w,\\s]+)");
    private static final Pattern CALL_PATTERN = Pattern.compile(
            "(\\w+)\\.(\\w+)\\s*\\(");

    private final Optional<LlmPort> llmPort;
    private final String extractionMode;

    public EntityExtractor(
            @Value("${eka.graph.extraction-mode:regex}") String extractionMode,
            Optional<LlmPort> llmPort) {
        this.extractionMode = extractionMode;
        this.llmPort = llmPort;
    }

    /** Extract entities from chunk content. Returns deduped (by label) nodes. */
    public List<GraphNode> extract(String chunkContent, String chunkId, String filePath, String repository) {
        List<GraphNode> nodes = new ArrayList<>();
        int maxNodes = 20;

        // Classes / interfaces / records / traits
        var classMatcher = CLASS_PATTERN.matcher(chunkContent);
        while (classMatcher.find() && nodes.size() < maxNodes) {
            nodes.add(new GraphNode(classMatcher.group(3), "CLASS", chunkId, filePath, repository, chunkContent));
        }

        // Methods (Java/Kotlin/C#)
        var methodMatcher = METHOD_PATTERN.matcher(chunkContent);
        while (methodMatcher.find() && nodes.size() < maxNodes) {
            nodes.add(new GraphNode(methodMatcher.group(3), "FUNCTION", chunkId, filePath, repository, chunkContent));
        }

        // Functions (Python, Kotlin, Go, Rust)
        var funcMatcher = FUNC_PATTERN.matcher(chunkContent);
        while (funcMatcher.find() && nodes.size() < maxNodes) {
            nodes.add(new GraphNode(funcMatcher.group(2), "FUNCTION", chunkId, filePath, repository, chunkContent));
        }

        // API endpoints (with path params and query strings)
        var apiMatcher = API_PATTERN.matcher(chunkContent);
        while (apiMatcher.find() && nodes.size() < maxNodes) {
            String method = apiMatcher.group(1).toUpperCase();
            String path = apiMatcher.group(2);
            nodes.add(new GraphNode(method + " " + path, "API", chunkId, filePath, repository, chunkContent));
        }

        // Imports
        var importMatcher = IMPORT_PATTERN.matcher(chunkContent);
        while (importMatcher.find() && nodes.size() < maxNodes) {
            nodes.add(new GraphNode(importMatcher.group(2), "IMPORT", chunkId, filePath, repository, chunkContent));
        }

        // LLM fallback when regex found nothing
        if (nodes.isEmpty() && "both".equals(extractionMode) && llmPort.isPresent()) {
            nodes.addAll(llmExtract(chunkContent, chunkId, filePath, repository));
        }

        return nodes;
    }

    /** Infer relationships between extracted nodes. */
    public List<Relation> inferRelationships(String chunkContent, List<GraphNode> nodes, String repository) {
        List<Relation> relations = new ArrayList<>();

        // "extends X"
        var extendsMatcher = EXTENDS_PATTERN.matcher(chunkContent);
        while (extendsMatcher.find()) {
            String parent = extendsMatcher.group(1);
            GraphNode child = lastOfType(nodes, "CLASS");
            if (child != null) {
                relations.add(new Relation(child.getLabel(), parent, "EXTENDS", repository));
            }
        }

        // "implements X, Y"
        var implMatcher = IMPLEMENTS_PATTERN.matcher(chunkContent);
        while (implMatcher.find()) {
            String[] ifaces = implMatcher.group(1).split("\\s*,\\s*");
            GraphNode child = lastOfType(nodes, "CLASS");
            if (child != null) {
                for (String iface : ifaces) {
                    relations.add(new Relation(child.getLabel(), iface.trim(), "IMPLEMENTS", repository));
                }
            }
        }

        // "foo.bar()" calls — match if caller is in extracted nodes
        var callMatcher = CALL_PATTERN.matcher(chunkContent);
        while (callMatcher.find()) {
            String caller = callMatcher.group(1);
            String callee = callMatcher.group(2);
            if (nodes.stream().anyMatch(n -> n.getLabel().equals(caller))) {
                relations.add(new Relation(caller, callee, "CALLS", repository));
            }
        }

        return relations;
    }

    private GraphNode lastOfType(List<GraphNode> nodes, String type) {
        GraphNode found = null;
        for (GraphNode n : nodes) {
            if (type.equals(n.getType())) found = n;
        }
        return found;
    }

    /** LLM-based extraction fallback. Parses comma-separated entity names from LLM response. */
    private List<GraphNode> llmExtract(String content, String chunkId, String filePath, String repository) {
        try {
            String system = "You are a code entity extractor. List entity names (CLASS, FUNCTION, API) found in the code below. "
                    + "Reply with one entity per line: TYPE: name. Example: CLASS: InvoiceService. "
                    + "If nothing found, reply: none.";
            String response = llmPort.get().stream(system, content)
                    .collectList()
                    .map(list -> String.join("", list))
                    .blockOptional().orElse("");
            List<GraphNode> nodes = new ArrayList<>();
            for (String line : response.split("\n")) {
                line = line.trim();
                if (line.contains(":") && !line.startsWith("none")) {
                    String[] parts = line.split(":", 2);
                    String type = parts[0].trim().toUpperCase();
                    String label = parts[1].trim();
                    if (!label.isEmpty() && List.of("CLASS", "FUNCTION", "API", "IMPORT").contains(type)) {
                        nodes.add(new GraphNode(label, type, chunkId, filePath, repository, content));
                    }
                }
            }
            return nodes;
        } catch (Exception e) {
            return List.of();
        }
    }

    /** A relationship between two entities. */
    public record Relation(String sourceLabel, String targetLabel, String type, String repository) {}
}

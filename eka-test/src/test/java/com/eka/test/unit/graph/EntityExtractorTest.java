package com.eka.test.unit.graph;

import com.eka.graph.application.service.EntityExtractor;
import com.eka.graph.domain.model.GraphNode;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EntityExtractorTest {

    private final EntityExtractor extractor = new EntityExtractor("regex", Optional.empty());

    @Test
    void extractsJavaClass() {
        var code = "public class InvoiceService extends BaseService {";
        var nodes = extractor.extract(code, "c1", "InvoiceService.java", "billing");
        assertEquals(1, nodes.size());
        assertEquals("CLASS", nodes.get(0).getType());
        assertEquals("InvoiceService", nodes.get(0).getLabel());
    }

    @Test
    void extractsJavaInterface() {
        var code = "public interface PaymentGateway {";
        var nodes = extractor.extract(code, "c1", "PaymentGateway.java", "billing");
        assertTrue(nodes.stream().anyMatch(n -> "PaymentGateway".equals(n.getLabel())));
    }

    @Test
    void extractsJavaRecord() {
        var code = "public record CreateInvoiceRequest(String name, double amount) {}";
        var nodes = extractor.extract(code, "c1", "CreateInvoiceRequest.java", "billing");
        assertTrue(nodes.stream().anyMatch(n -> "CreateInvoiceRequest".equals(n.getLabel())));
    }

    @Test
    void extractsMethod() {
        var code = "public String createInvoice(InvoiceRequest req) { return null; }";
        var nodes = extractor.extract(code, "c1", "InvoiceService.java", "billing");
        assertTrue(nodes.stream().anyMatch(n -> "FUNCTION".equals(n.getType()) && "createInvoice".equals(n.getLabel())));
    }

    @Test
    void extractsPythonFunction() {
        var code = "def calculate_total(items):\n    return sum(items)";
        var nodes = extractor.extract(code, "c1", "calc.py", "billing");
        assertTrue(nodes.stream().anyMatch(n -> "FUNCTION".equals(n.getType()) && "calculate_total".equals(n.getLabel())));
    }

    @Test
    void extractsApiEndpoint() {
        var code = "get '/api/v1/invoices' do\n  render json: Invoice.all\nend";
        var nodes = extractor.extract(code, "c1", "routes.rb", "billing");
        assertTrue(nodes.stream().anyMatch(n -> "API".equals(n.getType()) && n.getLabel().contains("/api/v1/invoices")));
    }

    @Test
    void extractsApiEndpointWithPathParams() {
        var code = "get '/api/v1/users/{id}/invoices'";
        var nodes = extractor.extract(code, "c1", "routes.rb", "billing");
        assertTrue(nodes.stream().anyMatch(n -> "API".equals(n.getType()) && n.getLabel().contains("{id}")));
    }

    @Test
    void extractsImport() {
        var code = "import com.example.dto.InvoiceRequest;";
        var nodes = extractor.extract(code, "c1", "InvoiceService.java", "billing");
        assertTrue(nodes.stream().anyMatch(n -> "IMPORT" .equals(n.getType())));
    }

    @Test
    void emptyContentReturnsEmpty() {
        assertTrue(extractor.extract("", "c1", "f.java", "repo").isEmpty());
    }

    @Test
    void maxNodesCapped() {
        var code = ("public class A {}\n").repeat(50);
        var nodes = extractor.extract(code, "c1", "f.java", "repo");
        assertTrue(nodes.size() <= 20);
    }

    @Test
    void infersExtendsRelationship() {
        var code = "public class InvoiceService extends BaseService {}";
        var nodes = extractor.extract(code, "c1", "InvoiceService.java", "billing");
        var relations = extractor.inferRelationships(code, nodes, "billing");
        assertTrue(relations.stream().anyMatch(r ->
                "EXTENDS".equals(r.type()) && "InvoiceService".equals(r.sourceLabel()) && "BaseService".equals(r.targetLabel())));
    }

    @Test
    void infersImplementsRelationship() {
        var code = "public class InvoiceService implements PaymentGateway, Auditable {}";
        var nodes = extractor.extract(code, "c1", "InvoiceService.java", "billing");
        var relations = extractor.inferRelationships(code, nodes, "billing");
        assertTrue(relations.stream().anyMatch(r -> "IMPLEMENTS".equals(r.type()) && "PaymentGateway".equals(r.targetLabel())));
        assertTrue(relations.stream().anyMatch(r -> "IMPLEMENTS".equals(r.type()) && "Auditable".equals(r.targetLabel())));
    }

    @Test
    void infersCallRelationship() {
        var code = "paymentService.process(invoice);";
        var nodes = List.of(new GraphNode("paymentService", "CLASS", "c1", "f.java", "billing"));
        var relations = extractor.inferRelationships(code, nodes, "billing");
        assertTrue(relations.stream().anyMatch(r ->
                "CALLS".equals(r.type()) && "paymentService".equals(r.sourceLabel()) && "process".equals(r.targetLabel())));
    }
}

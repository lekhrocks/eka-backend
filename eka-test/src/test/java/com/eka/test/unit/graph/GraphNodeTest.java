package com.eka.test.unit.graph;

import com.eka.graph.domain.model.GraphNode;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GraphNodeTest {

    @Test
    void equalsByLabelFilePathAndType() {
        var a = new GraphNode("InvoiceService", "CLASS", "c1", "InvoiceService.java", "repo");
        var b = new GraphNode("InvoiceService", "CLASS", "c2", "InvoiceService.java", "repo");
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
    }

    @Test
    void differentLabelsNotEqual() {
        var a = new GraphNode("InvoiceService", "CLASS", "c1", "InvoiceService.java", "repo");
        var b = new GraphNode("PaymentService", "CLASS", "c2", "PaymentService.java", "repo");
        assertNotEquals(a, b);
    }

    @Test
    void differentTypesNotEqual() {
        var a = new GraphNode("InvoiceService", "CLASS", "c1", "InvoiceService.java", "repo");
        var b = new GraphNode("InvoiceService", "FUNCTION", "c2", "InvoiceService.java", "repo");
        assertNotEquals(a, b);
    }

    @Test
    void dedupInSet() {
        var set = new HashSet<GraphNode>();
        set.add(new GraphNode("InvoiceService", "CLASS", "c1", "InvoiceService.java", "repo"));
        set.add(new GraphNode("InvoiceService", "CLASS", "c2", "InvoiceService.java", "repo"));
        assertEquals(1, set.size());
    }

    @Test
    void contentTruncatedTo200Chars() {
        var longContent = "a".repeat(500);
        var node = new GraphNode("X", "CLASS", "c1", "f.java", "repo", longContent);
        assertTrue(node.getContent().length() <= 200);
    }

    @Test
    void nullContentAllowed() {
        var node = new GraphNode("X", "CLASS", "c1", "f.java", "repo", null);
        assertEquals("X", node.getLabel());
    }
}

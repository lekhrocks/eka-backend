package com.eka.config;

import com.eka.auth.infrastructure.security.JwtService;
import com.eka.common.domain.enums.IngestionStatus;
import com.eka.common.domain.enums.Role;
import com.eka.common.domain.model.*;
import com.eka.common.domain.port.EmbeddingPort;
import com.eka.ingestion.infrastructure.persistence.DocumentRepository;
import com.eka.ingestion.infrastructure.persistence.SourceRepository;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
@Profile("local")
@RequiredArgsConstructor
@Slf4j
public class MockDataInitializer implements CommandLineRunner {

    private final EntityManager em;
    private final SourceRepository sourceRepo;
    private final DocumentRepository docRepo;
    private final EmbeddingPort embeddingPort;
    private final JwtService jwtService;

    @Override
    @Transactional
    public void run(String... args) {
        List<?> existing = em.createQuery("SELECT u.id FROM User u").setMaxResults(1).getResultList();
        if (!existing.isEmpty()) {
            log.info("Database already has data, skipping mock data init");
            return;
        }

        log.info("Seeding mock data...");

        // User (no manual ID — let GenerationType.UUID auto-generate)
        var user = new User();
        user.setEmail("demo@eka.dev");
        user.setName("Demo User");
        user.setRole(Role.ADMIN);
        user.setProvider("google");
        em.persist(user);
        em.flush();
        UUID userId = user.getId();
        log.info("Created user {} with id={}", user.getEmail(), userId);

        // Sources
        var githubSrc = Source.builder().name("payment-service").type(com.eka.common.domain.enums.SourceType.GITHUB)
                .url("https://github.com/org/payment-service").ownerId(userId).build();
        var swaggerSrc = Source.builder().name("Payment API Spec").type(com.eka.common.domain.enums.SourceType.SWAGGER)
                .url("https://api.example.com/openapi.json").ownerId(userId).build();
        var confluenceSrc = Source.builder().name("Engineering Wiki").type(com.eka.common.domain.enums.SourceType.CONFLUENCE)
                .url("https://confluence.internal/eng-wiki").ownerId(userId).build();
        sourceRepo.saveAll(List.of(githubSrc, swaggerSrc, confluenceSrc));

        // Documents
        var docs = List.of(
                doc(githubSrc.getId(), "InvoiceService.java", "java",
                        "public class InvoiceService extends BaseService {\n" +
                        "    private final PaymentGateway paymentGateway;\n" +
                        "    private final InvoiceRepository invoiceRepo;\n\n" +
                        "    public Invoice createInvoice(InvoiceRequest req) {\n" +
                        "        var invoice = new Invoice(req.amount(), req.currency());\n" +
                        "        invoice = invoiceRepo.save(invoice);\n" +
                        "        paymentGateway.process(invoice);\n" +
                        "        return invoice;\n" +
                        "    }\n\n" +
                        "    public List<Invoice> searchByCustomer(String customerId) {\n" +
                        "        return invoiceRepo.findByCustomerId(customerId);\n" +
                        "    }\n" +
                        "}"),
                doc(githubSrc.getId(), "PaymentGateway.java", "java",
                        "public interface PaymentGateway {\n" +
                        "    PaymentResult process(Invoice invoice);\n" +
                        "    PaymentResult refund(String transactionId);\n" +
                        "    PaymentStatus getStatus(String transactionId);\n" +
                        "}"),
                doc(githubSrc.getId(), "OrderController.java", "java",
                        "@RestController\n@RequestMapping(\"/api/v1/orders\")\n" +
                        "public class OrderController {\n\n" +
                        "    @PostMapping\n" +
                        "    public ResponseEntity<Order> createOrder(@RequestBody CreateOrderRequest req) {\n" +
                        "        var order = orderService.create(req);\n" +
                        "        return ResponseEntity.ok(order);\n" +
                        "    }\n\n" +
                        "    @GetMapping(\"/{id}\")\n" +
                        "    public ResponseEntity<Order> getOrder(@PathVariable UUID id) {\n" +
                        "        return orderService.findById(id)\n" +
                        "                .map(ResponseEntity::ok)\n" +
                        "                .orElse(ResponseEntity.notFound().build());\n" +
                        "    }\n" +
                        "}"),
                doc(swaggerSrc.getId(), "Payment API", "yaml",
                        "openapi: 3.0.0\ninfo:\n  title: Payment API\n  version: 1.0.0\n" +
                        "paths:\n  /api/v1/payments:\n    post:\n      summary: Process a payment\n" +
                        "      requestBody:\n        content:\n          application/json:\n" +
                        "            schema:\n              properties:\n" +
                        "                amount: { type: number }\n" +
                        "                currency: { type: string, enum: [USD, EUR, GBP] }\n" +
                        "  /api/v1/payments/{id}/refund:\n    post:\n      summary: Refund a payment\n"),
                doc(confluenceSrc.getId(), "Architecture Overview", "markdown",
                        "# Payment Service Architecture\n\n## Components\n" +
                        "- **InvoiceService** - Handles invoice lifecycle\n" +
                        "- **PaymentGateway** - Abstraction over payment processors\n" +
                        "- **OrderService** - Manages order workflow\n\n## Flow\n" +
                        "1. OrderController receives HTTP request\n" +
                        "2. OrderService validates and creates order\n" +
                        "3. InvoiceService generates invoice\n" +
                        "4. PaymentGateway processes payment")
        );
        docRepo.saveAll(docs);

        // Chunks with embeddings
        for (var doc : docs) {
            String content = doc.getContent().substring(0, Math.min(doc.getContent().length(), 500));
            float[] vec;
            try {
                vec = embeddingPort.embed(content).block();
                if (vec == null || vec.length == 0) vec = new float[1536];
            } catch (Exception e) {
                vec = new float[1536];
            }
            var chunk = DocumentChunk.builder()
                    .documentId(doc.getId())
                    .content(content).chunkIndex(0)
                    .repository("payment-service")
                    .filePath(doc.getFilePath()).language(doc.getLanguage())
                    .embedding(vec)
                    .build();
            em.persist(chunk);
        }

        // Conversation
        var conv = Conversation.builder().userId(userId).title("Mock conversation about payment flows").build();
        em.persist(conv);

        var msgs = List.of(
                Message.builder().conversationId(conv.getId()).role("user")
                        .content("How does the payment flow work?").build(),
                Message.builder().conversationId(conv.getId()).role("assistant")
                        .content("The payment flow works as follows:\n\n" +
                                "1. OrderController receives POST /api/v1/orders\n" +
                                "2. OrderService validates and creates an order\n" +
                                "3. InvoiceService generates an invoice\n" +
                                "4. PaymentGateway processes the payment\n\n" +
                                "The key interfaces are InvoiceService.java and PaymentGateway.java in the payment-service repository.")
                        .build(),
                Message.builder().conversationId(conv.getId()).role("user")
                        .content("What API endpoints are available?").build(),
                Message.builder().conversationId(conv.getId()).role("assistant")
                        .content("Based on the codebase, here are the available API endpoints:\n\n" +
                                "| Method | Path | Description |\n|--------|------|-------------|\n" +
                                "| POST | /api/v1/orders | Create a new order |\n" +
                                "| GET | /api/v1/orders/{id} | Get order by ID |\n" +
                                "| POST | /api/v1/payments | Process a payment |\n" +
                                "| POST | /api/v1/payments/{id}/refund | Refund a payment |\n\n" +
                                "These are defined in OrderController.java and the Payment API specification.")
                        .build()
        );
        for (var msg : msgs) em.persist(msg);

        // Print dev JWT
        String devToken = jwtService.sign(user);
        System.out.println("\n========================================");
        System.out.println("  DEV TOKEN (for local frontend testing):");
        System.out.println("  " + devToken);
        System.out.println("========================================\n");

        log.info("Mock data seeded: 1 user, 3 sources, {} docs, 1 conversation with {} messages",
                docs.size(), msgs.size());
    }

    private Document doc(UUID sourceId, String name, String lang, String content) {
        return Document.builder().sourceId(sourceId)
                .title(name).filePath("src/main/java/com/example/" + name)
                .fileType("source").language(lang).content(content)
                .contentHash(UUID.randomUUID().toString())
                .ingestionStatus(IngestionStatus.DONE).ingestedAt(Instant.now())
                .build();
    }
}
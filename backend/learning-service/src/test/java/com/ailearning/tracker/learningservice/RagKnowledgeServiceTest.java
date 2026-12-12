package com.ailearning.tracker.learningservice;

import com.ailearning.tracker.learningservice.model.LearningModule;
import com.ailearning.tracker.learningservice.model.RagChunk;
import com.ailearning.tracker.learningservice.model.RagDocument;
import com.ailearning.tracker.learningservice.repository.LearningModuleRepository;
import com.ailearning.tracker.learningservice.repository.RagChunkRepository;
import com.ailearning.tracker.learningservice.repository.RagDocumentRepository;
import com.ailearning.tracker.learningservice.service.RagKnowledgeService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class RagKnowledgeServiceTest {

    private final List<RagDocument> documents = new ArrayList<>();
    private final List<RagChunk> chunks = new ArrayList<>();
    private final AtomicLong seq = new AtomicLong(1);
    private RagKnowledgeService service;

    @BeforeEach
    void setUp() {
        documents.clear();
        chunks.clear();

        RagDocumentRepository docRepo = proxy(RagDocumentRepository.class, (m, a) -> switch (m) {
            case "save" -> {
                RagDocument d = (RagDocument) a[0];
                if (d.getId() == null) d.setId(seq.getAndIncrement());
                documents.removeIf(x -> x.getId().equals(d.getId()));
                documents.add(d);
                yield d;
            }
            case "findById" -> documents.stream().filter(d -> d.getId().equals(a[0])).findFirst();
            case "findByApprovedTrueOrderByUpdatedAtDesc" -> documents.stream().filter(d -> Boolean.TRUE.equals(d.getApproved())).toList();
            case "findAllByOrderByUpdatedAtDesc" -> documents;
            case "count" -> (long) documents.size();
            case "delete" -> {
                RagDocument d = (RagDocument) a[0];
                documents.removeIf(x -> x.getId().equals(d.getId()));
                yield null;
            }
            default -> List.of();
        });

        RagChunkRepository chunkRepo = proxy(RagChunkRepository.class, (m, a) -> switch (m) {
            case "saveAll" -> {
                List<RagChunk> saved = new ArrayList<>();
                for (Object item : (Iterable<?>) a[0]) {
                    RagChunk c = (RagChunk) item;
                    if (c.getId() == null) c.setId(seq.getAndIncrement());
                    chunks.add(c);
                    saved.add(c);
                }
                yield saved;
            }
            case "findByDocumentApprovedTrue" -> chunks.stream()
                    .filter(c -> c.getDocument() != null && Boolean.TRUE.equals(c.getDocument().getApproved()))
                    .toList();
            case "deleteByDocumentId" -> {
                chunks.removeIf(c -> c.getDocument().getId().equals(a[0]));
                yield null;
            }
            default -> List.of();
        });

        LearningModuleRepository moduleRepo = proxy(LearningModuleRepository.class, (m, a) -> List.of(
                LearningModule.builder().id(1L).phaseNumber(5).phaseName("Phase 5")
                        .title("Introduction to RAG").description("Retrieval Augmented Generation grounds LLMs.")
                        .category("RAG").subtopics("Embeddings, Vector Search").sequenceOrder(1).active(true).build()
        ));

        service = new RagKnowledgeService(docRepo, chunkRepo, moduleRepo, null, new ObjectMapper());
    }

    @Test
    void ingestsDocumentsChunksWithSectionsAndRetrievesWithSourceCitations() {
        service.seedInitialKnowledgeIfEmpty();
        assertFalse(documents.isEmpty());
        assertFalse(chunks.isEmpty());

        List<RagKnowledgeService.RetrievedChunk> hits = service.retrieve("How does RAG use embeddings and vectors?", "ALL", null, 3);
        assertFalse(hits.isEmpty());
        assertNotNull(hits.get(0).documentTitle());
        assertNotNull(hits.get(0).sectionTitle());
        assertTrue(hits.get(0).relevanceScore() >= 0.14);

        List<RagKnowledgeService.RetrievedChunk> emptyHits = service.retrieve("zzzzqx unrelated quantum banana", "ALL", null, 3);
        assertTrue(emptyHits.isEmpty());
    }

    @Test
    void extractsDocxZipXmlAndRespectsApprovalGate() throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos)) {
            zos.putNextEntry(new ZipEntry("word/document.xml"));
            zos.write("<w:document><w:p>Vector databases store embeddings for semantic similarity search.</w:p></w:document>"
                    .getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }

        RagDocument unapproved = service.ingestUploadedFile(
                "Docx Guide", "guide.docx", baos.toByteArray(), "UPLOADED_MATERIALS", null, "vector", false, 5L);
        assertFalse(unapproved.getApproved());
        assertTrue(service.retrieve("Vector databases semantic similarity", "UPLOADED_MATERIALS", null, 3).isEmpty());

        service.updateDocument(unapproved.getId(), null, null, null, null, true);
        List<RagKnowledgeService.RetrievedChunk> approvedHits =
                service.retrieve("Vector databases semantic similarity", "UPLOADED_MATERIALS", null, 3);
        assertFalse(approvedHits.isEmpty());
        assertEquals("DOCX", approvedHits.get(0).sourceType());
    }

    @SuppressWarnings("unchecked")
    private <T> T proxy(Class<T> iface, RepoHandler handler) {
        return (T) Proxy.newProxyInstance(iface.getClassLoader(), new Class<?>[]{iface},
                (proxyObj, method, args) -> handler.handle(method.getName(), args));
    }

    @FunctionalInterface
    private interface RepoHandler {
        Object handle(String methodName, Object[] args);
    }
}

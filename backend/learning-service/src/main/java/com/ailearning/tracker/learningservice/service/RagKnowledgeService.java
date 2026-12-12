package com.ailearning.tracker.learningservice.service;

import com.ailearning.tracker.learningservice.ai.LlmProviderClient;
import com.ailearning.tracker.learningservice.model.LearningModule;
import com.ailearning.tracker.learningservice.model.RagChunk;
import com.ailearning.tracker.learningservice.model.RagDocument;
import com.ailearning.tracker.learningservice.repository.LearningModuleRepository;
import com.ailearning.tracker.learningservice.repository.RagChunkRepository;
import com.ailearning.tracker.learningservice.repository.RagDocumentRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@Service
@Order(3)
public class RagKnowledgeService implements CommandLineRunner {

    private static final int MAX_UPLOAD_BYTES = 5 * 1024 * 1024;
    private static final int MAX_ZIP_ENTRIES = 200;
    private static final int HASH_VEC_DIM = 64;

    private final RagDocumentRepository documentRepository;
    private final RagChunkRepository chunkRepository;
    private final LearningModuleRepository moduleRepository;
    private final LlmProviderClient llmProviderClient;
    private final ObjectMapper objectMapper;

    public RagKnowledgeService(
            RagDocumentRepository documentRepository,
            RagChunkRepository chunkRepository,
            LearningModuleRepository moduleRepository,
            LlmProviderClient llmProviderClient,
            ObjectMapper objectMapper) {
        this.documentRepository = documentRepository;
        this.chunkRepository = chunkRepository;
        this.moduleRepository = moduleRepository;
        this.llmProviderClient = llmProviderClient;
        this.objectMapper = objectMapper;
    }

    @Override
    public void run(String... args) {
        seedInitialKnowledgeIfEmpty();
    }

    @Transactional
    public void seedInitialKnowledgeIfEmpty() {
        if (documentRepository.count() > 0) {
            return;
        }
        List<LearningModule> modules = moduleRepository.findByActiveTrueOrderBySequenceOrderAsc();
        for (LearningModule m : modules) {
            StringBuilder body = new StringBuilder();
            body.append("## Overview\n").append(safe(m.getDescription())).append("\n\n");
            if (m.getSubtopics() != null && !m.getSubtopics().isBlank()) {
                body.append("## Key Subtopics\n").append(m.getSubtopics()).append("\n\n");
            }
            if (m.getLearningObjectives() != null && !m.getLearningObjectives().isBlank()) {
                body.append("## Learning Objectives\n").append(m.getLearningObjectives()).append("\n\n");
            }
            if (m.getReadingMaterial() != null && !m.getReadingMaterial().isBlank()) {
                body.append("## Reading Material\n").append(m.getReadingMaterial()).append("\n\n");
            }
            if (m.getMarkdownContent() != null && !m.getMarkdownContent().isBlank()) {
                body.append("## Study Notes\n").append(m.getMarkdownContent()).append("\n\n");
            }
            if (m.getPracticalExercises() != null && !m.getPracticalExercises().isBlank()) {
                body.append("## Practical Exercises\n").append(m.getPracticalExercises()).append("\n");
            }
            ingestTextInternal(m.getTitle(), "MODULE", "CORE_CURRICULUM", m.getId(),
                    m.getCategory() + "," + m.getPhaseName(), body.toString(), true, null);
        }

        ingestTextInternal(
                "AI Engineering Quick Reference: Embeddings, RAG & Agents",
                "MARKDOWN",
                "REFERENCE_GUIDES",
                null,
                "rag,embeddings,vectors,agents,java,spring-boot",
                """
                ## What are Embeddings?
                Embeddings convert text, code, or images into dense numerical vectors so semantically similar ideas sit close together in vector space. Cosine similarity finds meaning matches even when exact keywords differ.
                
                ## Retrieval-Augmented Generation (RAG)
                RAG retrieves top matching chunks from an approved knowledge base before prompting the LLM, grounding answers in verified sources with citations and reducing hallucinations. Unlike fine-tuning (which alters model weights), RAG injects dynamic up-to-date facts at inference time.
                
                ## Java & Spring Boot RAG Pattern
                In Spring Boot, compute or fetch query embeddings via HttpClient, score chunks from a vector store or PostgreSQL/pgvector/MySQL index, assemble delimited context blocks, and cite source document titles and section headings.
                
                ## AI Agents & Function Calling
                An AI Agent loops through planning, invoking validated external tools (search, database lookup, calculators), observing tool results, memory retrieval, and deciding when the goal is satisfied.
                """,
                true,
                null
        );
    }

    public List<RagDocument> listDocuments(boolean approvedOnly) {
        return approvedOnly ? documentRepository.findByApprovedTrueOrderByUpdatedAtDesc()
                : documentRepository.findAllByOrderByUpdatedAtDesc();
    }

    @Transactional
    public RagDocument ingestUploadedFile(
            String title,
            String filename,
            byte[] fileBytes,
            String collectionName,
            Long moduleId,
            String tags,
            boolean approved,
            Long uploadedBy) {
        if (fileBytes == null || fileBytes.length == 0) {
            throw new IllegalArgumentException("Uploaded file cannot be empty.");
        }
        if (fileBytes.length > MAX_UPLOAD_BYTES) {
            throw new IllegalArgumentException("File exceeds maximum allowed 5 MB limit.");
        }

        String lower = filename != null ? filename.toLowerCase() : "document.txt";
        String sourceType = detectSourceType(lower);
        String extractedText = switch (sourceType) {
            case "DOCX" -> extractZipXmlText(fileBytes, "word/document.xml");
            case "PPTX" -> extractZipXmlText(fileBytes, "ppt/slides/slide");
            case "PDF" -> extractSafePdfText(fileBytes);
            default -> new String(fileBytes, StandardCharsets.UTF_8);
        };

        if (extractedText.isBlank()) {
            throw new IllegalArgumentException("Could not extract readable text from uploaded " + sourceType + " file.");
        }
        String docTitle = (title != null && !title.isBlank()) ? title.trim() : (filename != null ? filename : "Uploaded Material");
        return ingestTextInternal(docTitle, sourceType,
                collectionName != null && !collectionName.isBlank() ? collectionName : "UPLOADED_MATERIALS",
                moduleId, tags, extractedText, approved, uploadedBy);
    }

    @Transactional
    public RagDocument ingestTextInternal(
            String title,
            String sourceType,
            String collectionName,
            Long moduleId,
            String tags,
            String rawText,
            boolean approved,
            Long uploadedBy) {

        String hash = sha256(rawText);
        RagDocument doc = documentRepository.save(RagDocument.builder()
                .title(title)
                .sourceType(sourceType != null ? sourceType.toUpperCase() : "MARKDOWN")
                .collectionName(collectionName != null ? collectionName : "CORE_CURRICULUM")
                .moduleId(moduleId)
                .metadataTags(tags)
                .contentHash(hash)
                .approved(approved)
                .uploadedBy(uploadedBy)
                .updatedAt(LocalDateTime.now())
                .build());

        List<ChunkDraft> drafts = chunkTextWithSections(rawText, 550, 90);
        List<RagChunk> entities = new ArrayList<>();
        for (int i = 0; i < drafts.size(); i++) {
            ChunkDraft d = drafts.get(i);
            double[] vec = computeHybridEmbedding(d.content());
            entities.add(RagChunk.builder()
                    .document(doc)
                    .chunkIndex(i)
                    .sectionTitle(d.sectionTitle())
                    .content(d.content())
                    .embeddingJson(serializeVector(vec))
                    .keywords(extractKeywords(d.content()))
                    .build());
        }
        chunkRepository.saveAll(entities);
        return doc;
    }

    @Transactional
    public RagDocument updateDocument(Long id, String title, String collectionName, String tags, String updatedContent, Boolean approved) {
        RagDocument doc = documentRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("RAG document not found: " + id));
        if (title != null && !title.isBlank()) doc.setTitle(title.trim());
        if (collectionName != null && !collectionName.isBlank()) doc.setCollectionName(collectionName.trim());
        if (tags != null) doc.setMetadataTags(tags);
        if (approved != null) doc.setApproved(approved);
        doc.setUpdatedAt(LocalDateTime.now());
        doc = documentRepository.save(doc);

        if (updatedContent != null && !updatedContent.isBlank()) {
            chunkRepository.deleteByDocumentId(doc.getId());
            List<ChunkDraft> drafts = chunkTextWithSections(updatedContent, 550, 90);
            List<RagChunk> entities = new ArrayList<>();
            for (int i = 0; i < drafts.size(); i++) {
                ChunkDraft d = drafts.get(i);
                entities.add(RagChunk.builder()
                        .document(doc)
                        .chunkIndex(i)
                        .sectionTitle(d.sectionTitle())
                        .content(d.content())
                        .embeddingJson(serializeVector(computeHybridEmbedding(d.content())))
                        .keywords(extractKeywords(d.content()))
                        .build());
            }
            chunkRepository.saveAll(entities);
        }
        return doc;
    }

    @Transactional
    public void deleteDocument(Long id) {
        RagDocument doc = documentRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("RAG document not found: " + id));
        chunkRepository.deleteByDocumentId(doc.getId());
        documentRepository.delete(doc);
    }

    public List<RetrievedChunk> retrieve(String query, String collectionName, Long moduleId, int topK) {
        if (query == null || query.isBlank()) {
            return List.of();
        }
        List<RagChunk> approvedChunks = chunkRepository.findByDocumentApprovedTrue();
        if (approvedChunks.isEmpty()) {
            return List.of();
        }

        double[] queryVec = computeHybridEmbedding(query);
        Set<String> queryTerms = tokenize(query);

        List<RetrievedChunk> scored = new ArrayList<>();
        for (RagChunk chunk : approvedChunks) {
            RagDocument doc = chunk.getDocument();
            if (collectionName != null && !collectionName.isBlank()
                    && !collectionName.equalsIgnoreCase("ALL")
                    && !collectionName.equalsIgnoreCase(doc.getCollectionName())) {
                continue;
            }
            if (moduleId != null && doc.getModuleId() != null && !moduleId.equals(doc.getModuleId())) {
                // Keep general reference guides if moduleId specified, skip mismatched module docs
                if ("MODULE".equalsIgnoreCase(doc.getSourceType())) {
                    continue;
                }
            }

            double semantic = cosineSimilarity(queryVec, parseVector(chunk.getEmbeddingJson()));
            double lexical = keywordOverlap(queryTerms, chunk.getContent() + " " + safe(doc.getTitle()) + " " + safe(chunk.getSectionTitle()));
            double score = Math.round((0.55 * semantic + 0.45 * lexical) * 1000.0) / 1000.0;
            if (score >= 0.14) {
                scored.add(new RetrievedChunk(
                        doc.getId(),
                        doc.getTitle(),
                        doc.getSourceType(),
                        doc.getCollectionName(),
                        chunk.getSectionTitle() != null ? chunk.getSectionTitle() : "Main",
                        chunk.getContent(),
                        score
                ));
            }
        }

        return scored.stream()
                .sorted(Comparator.comparingDouble(RetrievedChunk::relevanceScore).reversed())
                .limit(Math.max(1, topK))
                .toList();
    }

    private List<ChunkDraft> chunkTextWithSections(String rawText, int maxChunkSize, int overlap) {
        String[] lines = rawText.replace("\r\n", "\n").split("\n");
        List<ChunkDraft> chunks = new ArrayList<>();
        String currentSection = "Overview";
        StringBuilder buffer = new StringBuilder();

        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.startsWith("#")) {
                if (buffer.length() > 30) {
                    emitSizedChunks(chunks, currentSection, buffer.toString().trim(), maxChunkSize, overlap);
                    buffer.setLength(0);
                }
                currentSection = trimmed.replaceFirst("^#+\\s*", "").trim();
                if (currentSection.isEmpty()) currentSection = "Section";
            } else {
                buffer.append(line).append("\n");
                if (buffer.length() >= maxChunkSize) {
                    emitSizedChunks(chunks, currentSection, buffer.toString().trim(), maxChunkSize, overlap);
                    buffer.setLength(0);
                }
            }
        }
        if (buffer.length() > 0) {
            emitSizedChunks(chunks, currentSection, buffer.toString().trim(), maxChunkSize, overlap);
        }
        return chunks;
    }

    private void emitSizedChunks(List<ChunkDraft> out, String section, String text, int maxSize, int overlap) {
        if (text.length() <= maxSize) {
            out.add(new ChunkDraft(section, text));
            return;
        }
        int step = Math.max(100, maxSize - overlap);
        for (int start = 0; start < text.length(); start += step) {
            int end = Math.min(text.length(), start + maxSize);
            out.add(new ChunkDraft(section, text.substring(start, end).trim()));
            if (end >= text.length()) break;
        }
    }

    private String detectSourceType(String lowerFilename) {
        if (lowerFilename.endsWith(".pdf")) return "PDF";
        if (lowerFilename.endsWith(".docx")) return "DOCX";
        if (lowerFilename.endsWith(".pptx")) return "PPTX";
        if (lowerFilename.endsWith(".md") || lowerFilename.endsWith(".markdown")) return "MARKDOWN";
        if (lowerFilename.endsWith(".java") || lowerFilename.endsWith(".py")
                || lowerFilename.endsWith(".ts") || lowerFilename.endsWith(".js")
                || lowerFilename.endsWith(".sql")) return "CODE";
        return "DOC";
    }

    private String extractZipXmlText(byte[] bytes, String entryPrefix) {
        StringBuilder out = new StringBuilder();
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry entry;
            int count = 0;
            while ((entry = zis.getNextEntry()) != null && count++ < MAX_ZIP_ENTRIES) {
                String name = entry.getName().replace("\\", "/");
                if (name.startsWith(entryPrefix) && name.endsWith(".xml")) {
                    String xml = new String(zis.readNBytes(1024 * 1024), StandardCharsets.UTF_8);
                    String stripped = xml.replaceAll("<[^>]+>", " ").replaceAll("\\s+", " ").trim();
                    if (!stripped.isBlank()) {
                        out.append("## ").append(name).append("\n").append(stripped).append("\n\n");
                    }
                }
            }
        } catch (Exception ex) {
            return "";
        }
        return out.toString().trim();
    }

    private String extractSafePdfText(byte[] bytes) {
        String raw = new String(bytes, StandardCharsets.ISO_8859_1);
        Pattern literalPattern = Pattern.compile("\\(([\\x20-\\x7E]{3,200})\\)\\s*Tj");
        Matcher matcher = literalPattern.matcher(raw);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            sb.append(matcher.group(1).replace("\\(", "(").replace("\\)", ")")).append(" ");
        }
        if (sb.length() >= 30) {
            return sb.toString().trim();
        }
        // Fallback printable ASCII text extraction for uncompressed PDFs or text-based streams
        String printable = raw.replaceAll("[^\\x20-\\x7E\\n]", " ").replaceAll("\\s{2,}", " ").trim();
        return printable.length() > 40 ? printable.substring(0, Math.min(printable.length(), 15000)) : "";
    }

    private double[] computeHybridEmbedding(String text) {
        double[] external = llmProviderClient != null ? llmProviderClient.generateEmbedding(text) : null;
        if (external != null && external.length > 0) {
            return external;
        }
        double[] vec = new double[HASH_VEC_DIM];
        for (String term : tokenize(text)) {
            int bucket = Math.abs(term.hashCode()) % HASH_VEC_DIM;
            vec[bucket] += 1.0;
        }
        double norm = 0.0;
        for (double v : vec) norm += v * v;
        norm = Math.sqrt(norm);
        if (norm > 0) {
            for (int i = 0; i < vec.length; i++) vec[i] /= norm;
        }
        return vec;
    }

    private double cosineSimilarity(double[] a, double[] b) {
        if (a == null || b == null || a.length == 0 || b.length == 0 || a.length != b.length) return 0.0;
        double dot = 0.0, na = 0.0, nb = 0.0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            na += a[i] * a[i];
            nb += b[i] * b[i];
        }
        return (na == 0 || nb == 0) ? 0.0 : dot / (Math.sqrt(na) * Math.sqrt(nb));
    }

    private double keywordOverlap(Set<String> queryTerms, String candidateText) {
        if (queryTerms.isEmpty() || candidateText == null) return 0.0;
        Set<String> cand = tokenize(candidateText);
        if (cand.isEmpty()) return 0.0;
        long hits = queryTerms.stream().filter(cand::contains).count();
        return (double) hits / Math.max(1, queryTerms.size());
    }

    private Set<String> tokenize(String text) {
        if (text == null) return Set.of();
        Set<String> stop = Set.of("what", "is", "the", "a", "an", "how", "why", "and", "or", "in", "to", "for", "of", "with", "me", "explain");
        Set<String> out = new LinkedHashSet<>();
        for (String w : text.toLowerCase().split("[^a-z0-9]+")) {
            if (w.length() >= 2 && !stop.contains(w)) {
                out.add(w);
            }
        }
        return out;
    }

    private String extractKeywords(String text) {
        return String.join(",", tokenize(text).stream().limit(15).toList());
    }

    private String serializeVector(double[] vec) {
        try {
            return objectMapper.writeValueAsString(vec);
        } catch (Exception ex) {
            return "[]";
        }
    }

    private double[] parseVector(String json) {
        try {
            List<Double> list = objectMapper.readValue(json, new TypeReference<>() {});
            double[] arr = new double[list.size()];
            for (int i = 0; i < list.size(); i++) arr[i] = list.get(i);
            return arr;
        } catch (Exception ex) {
            return new double[0];
        }
    }

    private String sha256(String raw) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] dig = md.digest(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : dig) hex.append(String.format("%02x", b));
            return hex.toString();
        } catch (Exception ex) {
            return "";
        }
    }

    private String safe(String s) {
        return s != null ? s : "";
    }

    private record ChunkDraft(String sectionTitle, String content) {}

    public record RetrievedChunk(
            Long documentId,
            String documentTitle,
            String sourceType,
            String collectionName,
            String sectionTitle,
            String snippet,
            double relevanceScore
    ) {}
}

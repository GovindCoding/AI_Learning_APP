package com.ailearning.tracker.learningservice.controller;

import com.ailearning.tracker.learningservice.security.AuthenticatedUser;
import com.ailearning.tracker.learningservice.security.JwtUserResolver;
import com.ailearning.tracker.learningservice.service.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/companion")
public class CompanionController {

    private final CompanionMemoryService memoryService;
    private final RagKnowledgeService ragService;
    private final CodePlaygroundService playgroundService;
    private final ProjectAndInterviewService projectAndInterviewService;
    private final CompanionAdminService adminService;
    private final MentorService mentorService;
    private final LearnerKnowledgeService knowledgeService;
    private final JwtUserResolver jwtUserResolver;

    public CompanionController(
            CompanionMemoryService memoryService,
            RagKnowledgeService ragService,
            CodePlaygroundService playgroundService,
            ProjectAndInterviewService projectAndInterviewService,
            CompanionAdminService adminService,
            MentorService mentorService,
            LearnerKnowledgeService knowledgeService,
            JwtUserResolver jwtUserResolver) {
        this.memoryService = memoryService;
        this.ragService = ragService;
        this.playgroundService = playgroundService;
        this.projectAndInterviewService = projectAndInterviewService;
        this.adminService = adminService;
        this.mentorService = mentorService;
        this.knowledgeService = knowledgeService;
        this.jwtUserResolver = jwtUserResolver;
    }

    // ---------- Learner Knowledge Model (Topics, Dependencies, Confidence, Evidence) ----------

    @GetMapping("/knowledge-model")
    public ResponseEntity<?> getKnowledgeDashboard(HttpServletRequest request) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        return ResponseEntity.ok(knowledgeService.getKnowledgeDashboard(user.userId()));
    }

    @PostMapping("/knowledge-model/evidence")
    public ResponseEntity<?> recordKnowledgeEvidence(HttpServletRequest request, @RequestBody Map<String, Object> payload) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        String topic = payload.get("topic") != null ? payload.get("topic").toString() : "AI Fundamentals";
        String evidenceType = payload.get("evidenceType") != null ? payload.get("evidenceType").toString() : "EXPOSURE_ONLY";
        double score = payload.get("score") != null ? Double.parseDouble(payload.get("score").toString()) : 50.0;
        String detail = payload.get("detail") != null ? payload.get("detail").toString() : "";
        return ResponseEntity.ok(knowledgeService.recordVerifiedEvidence(user.userId(), topic, evidenceType, score, detail));
    }

    // ---------- Preferences (Teaching / Interaction / Language / Voice / Reminders) ----------

    @GetMapping("/preferences")
    public ResponseEntity<?> getPreferences(HttpServletRequest request) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        return ResponseEntity.ok(memoryService.getOrCreatePreference(user.userId()));
    }

    @PutMapping("/preferences")
    public ResponseEntity<?> updatePreferences(HttpServletRequest request, @RequestBody Map<String, Object> payload) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        return ResponseEntity.ok(memoryService.updatePreference(user.userId(), payload));
    }

    // ---------- Personalized Learning Memory (CRUD) ----------

    @GetMapping("/memories")
    public ResponseEntity<?> listMemories(HttpServletRequest request) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        return ResponseEntity.ok(memoryService.listMemories(user.userId()));
    }

    @PostMapping("/memories")
    public ResponseEntity<?> addMemory(HttpServletRequest request, @RequestBody Map<String, String> payload) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        return ResponseEntity.ok(memoryService.addMemory(
                user.userId(),
                payload.get("memoryType"),
                payload.get("topic"),
                payload.get("content"),
                payload.get("confidenceLevel"),
                "USER"
        ));
    }

    @PutMapping("/memories/{id}")
    public ResponseEntity<?> updateMemory(
            HttpServletRequest request, @PathVariable Long id, @RequestBody Map<String, String> payload) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        try {
            return ResponseEntity.ok(memoryService.updateMemory(
                    user.userId(), id, payload.get("topic"), payload.get("content"),
                    payload.get("confidenceLevel"), payload.get("memoryType")));
        } catch (SecurityException ex) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.notFound().build();
        }
    }

    @DeleteMapping("/memories/{id}")
    public ResponseEntity<?> deleteMemory(HttpServletRequest request, @PathVariable Long id) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        try {
            memoryService.deleteMemory(user.userId(), id);
            return ResponseEntity.ok(Map.of("message", "Memory deleted."));
        } catch (SecurityException ex) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.notFound().build();
        }
    }

    @DeleteMapping("/memories")
    public ResponseEntity<?> clearAllMemories(HttpServletRequest request) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        int cleared = memoryService.clearAllMemories(user.userId());
        adminService.logAudit(user.userId(), "CLEAR_ALL_MEMORIES", "LEARNER_MEMORY", String.valueOf(user.userId()), "cleared=" + cleared);
        return ResponseEntity.ok(Map.of("clearedCount", cleared, "message", "All learning memories cleared."));
    }

    // ---------- RAG Knowledge Library & Search ----------

    @GetMapping("/rag/documents")
    public ResponseEntity<?> listRagDocuments(HttpServletRequest request, @RequestParam(defaultValue = "false") boolean includePending) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        boolean approvedOnly = !includePending || !user.isAdmin();
        return ResponseEntity.ok(ragService.listDocuments(approvedOnly));
    }

    @PostMapping("/rag/search")
    public ResponseEntity<?> searchRag(HttpServletRequest request, @RequestBody Map<String, Object> payload) {
        jwtUserResolver.requireAuthenticatedUser(request, null);
        String query = payload.get("query") != null ? payload.get("query").toString() : "";
        String collection = payload.get("collectionName") != null ? payload.get("collectionName").toString() : null;
        Long moduleId = payload.get("moduleId") != null ? Long.valueOf(payload.get("moduleId").toString()) : null;
        int topK = payload.get("topK") != null ? Integer.parseInt(payload.get("topK").toString()) : 5;
        return ResponseEntity.ok(ragService.retrieve(query, collection, moduleId, topK));
    }

    @PostMapping("/rag/documents")
    public ResponseEntity<?> ingestTextDocument(HttpServletRequest request, @RequestBody Map<String, Object> payload) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        String title = payload.get("title") != null ? payload.get("title").toString() : "Custom Learning Note";
        String sourceType = payload.get("sourceType") != null ? payload.get("sourceType").toString() : "MARKDOWN";
        String collection = payload.get("collectionName") != null ? payload.get("collectionName").toString() : "UPLOADED_MATERIALS";
        Long moduleId = payload.get("moduleId") != null ? Long.valueOf(payload.get("moduleId").toString()) : null;
        String tags = payload.get("tags") != null ? payload.get("tags").toString() : "";
        String content = payload.get("content") != null ? payload.get("content").toString() : "";
        boolean approved = user.isAdmin();
        var doc = ragService.ingestTextInternal(title, sourceType, collection, moduleId, tags, content, approved, user.userId());
        adminService.logAudit(user.userId(), "INGEST_RAG_TEXT", "RAG_DOCUMENT", String.valueOf(doc.getId()), "approved=" + approved);
        return ResponseEntity.ok(doc);
    }

    @PostMapping(value = "/rag/documents/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> uploadRagFile(
            HttpServletRequest request,
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) String title,
            @RequestParam(required = false) String collectionName,
            @RequestParam(required = false) Long moduleId,
            @RequestParam(required = false) String tags) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        try {
            boolean approved = user.isAdmin();
            var doc = ragService.ingestUploadedFile(title, file.getOriginalFilename(), file.getBytes(),
                    collectionName, moduleId, tags, approved, user.userId());
            adminService.logAudit(user.userId(), "UPLOAD_RAG_FILE", "RAG_DOCUMENT", String.valueOf(doc.getId()),
                    "file=" + file.getOriginalFilename() + ",approved=" + approved);
            return ResponseEntity.ok(doc);
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("message", ex.getMessage()));
        }
    }

    @PutMapping("/rag/documents/{id}")
    public ResponseEntity<?> updateRagDocument(
            HttpServletRequest request, @PathVariable Long id, @RequestBody Map<String, Object> payload) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        if (!user.isAdmin()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "Admin role required."));
        }
        Boolean approved = payload.get("approved") != null ? Boolean.parseBoolean(payload.get("approved").toString()) : null;
        var doc = ragService.updateDocument(id,
                payload.get("title") != null ? payload.get("title").toString() : null,
                payload.get("collectionName") != null ? payload.get("collectionName").toString() : null,
                payload.get("tags") != null ? payload.get("tags").toString() : null,
                payload.get("content") != null ? payload.get("content").toString() : null,
                approved);
        adminService.logAudit(user.userId(), "UPDATE_RAG_DOC", "RAG_DOCUMENT", String.valueOf(id), "approved=" + doc.getApproved());
        return ResponseEntity.ok(doc);
    }

    @DeleteMapping("/rag/documents/{id}")
    public ResponseEntity<?> deleteRagDocument(HttpServletRequest request, @PathVariable Long id) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        if (!user.isAdmin()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "Admin role required."));
        }
        ragService.deleteDocument(id);
        adminService.logAudit(user.userId(), "DELETE_RAG_DOC", "RAG_DOCUMENT", String.valueOf(id), "");
        return ResponseEntity.ok(Map.of("message", "Document deleted."));
    }

    // ---------- Visual Assistant & Code Playground ----------

    @PostMapping("/visual/analyze")
    public ResponseEntity<?> analyzeVisual(HttpServletRequest request, @RequestBody Map<String, Object> payload) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        Long moduleId = payload.get("moduleId") != null ? Long.valueOf(payload.get("moduleId").toString()) : null;
        String prompt = payload.get("prompt") != null ? payload.get("prompt").toString() : "";
        String imageBase64 = payload.get("imageBase64") != null ? payload.get("imageBase64").toString() : "";
        String mimeType = payload.get("mimeType") != null ? payload.get("mimeType").toString() : "image/png";
        try {
            return ResponseEntity.ok(mentorService.analyzeVisualInput(user.userId(), moduleId, prompt, imageBase64, mimeType));
        } catch (MentorService.RateLimitExceededException ex) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(Map.of("message", ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("message", ex.getMessage()));
        }
    }

    @GetMapping("/playground/exercises")
    public ResponseEntity<?> listPlaygroundExercises() {
        return ResponseEntity.ok(playgroundService.getExercises());
    }

    @PostMapping("/playground/analyze")
    public ResponseEntity<?> analyzeCode(HttpServletRequest request, @RequestBody Map<String, Object> payload) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        try {
            Map<String, Object> result = playgroundService.analyzeOrExecute(
                    payload.get("language") != null ? payload.get("language").toString() : "PYTHON",
                    payload.get("code") != null ? payload.get("code").toString() : "",
                    payload.get("mode") != null ? payload.get("mode").toString() : "REVIEW",
                    payload.get("actualOutput") != null ? payload.get("actualOutput").toString() : null,
                    payload.get("expectedOutput") != null ? payload.get("expectedOutput").toString() : null
            );
            if (Boolean.TRUE.equals(result.get("comparisonMatched"))) {
                knowledgeService.recordVerifiedEvidence(user.userId(),
                        String.valueOf(result.get("language")) + " Coding Exercise",
                        "CODING_EXERCISE", 85.0, "Verified expected output in Code Playground");
            }
            adminService.logAudit(user.userId(), "PLAYGROUND_ACTION", "CODE",
                    String.valueOf(result.get("language")), "mode=" + payload.get("mode"));
            return ResponseEntity.ok(result);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("message", ex.getMessage()));
        }
    }

    // ---------- Misconceptions & Smart Spaced Repetition ----------

    @GetMapping("/misconceptions")
    public ResponseEntity<?> listMisconceptions(HttpServletRequest request) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        return ResponseEntity.ok(memoryService.listMisconceptions(user.userId()));
    }

    @PutMapping("/misconceptions/{id}/resolve")
    public ResponseEntity<?> resolveMisconception(HttpServletRequest request, @PathVariable Long id) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        return ResponseEntity.ok(memoryService.resolveMisconception(user.userId(), id));
    }

    @GetMapping("/revisions/summary")
    public ResponseEntity<?> getRevisionSummary(HttpServletRequest request) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        return ResponseEntity.ok(memoryService.getWeeklyRevisionSummary(user.userId()));
    }

    @PostMapping("/revisions")
    public ResponseEntity<?> createRevisionCard(HttpServletRequest request, @RequestBody Map<String, Object> payload) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        Long moduleId = payload.get("moduleId") != null ? Long.valueOf(payload.get("moduleId").toString()) : null;
        return ResponseEntity.ok(memoryService.createRevisionCardIfAbsent(
                user.userId(),
                moduleId,
                payload.get("topic") != null ? payload.get("topic").toString() : "AI Concept",
                payload.get("questionFront") != null ? payload.get("questionFront").toString() : "",
                payload.get("answerBack") != null ? payload.get("answerBack").toString() : ""
        ));
    }

    @PostMapping("/revisions/{id}/review")
    public ResponseEntity<?> reviewRevisionCard(
            HttpServletRequest request, @PathVariable Long id, @RequestBody Map<String, Object> payload) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        int quality = payload.get("quality") != null ? Integer.parseInt(payload.get("quality").toString()) : 3;
        return ResponseEntity.ok(memoryService.submitRevisionReview(user.userId(), id, quality));
    }

    // ---------- Guided Projects & Mock Interviews & Insights ----------

    @GetMapping("/projects")
    public ResponseEntity<?> listProjects(HttpServletRequest request) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        return ResponseEntity.ok(projectAndInterviewService.listProjectsWithProgress(user.userId()));
    }

    @PostMapping("/projects/{projectId}/milestone")
    public ResponseEntity<?> advanceProjectMilestone(
            HttpServletRequest request, @PathVariable Long projectId, @RequestBody Map<String, Object> payload) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        int idx = payload.get("milestoneIndex") != null ? Integer.parseInt(payload.get("milestoneIndex").toString()) : 0;
        String notes = payload.get("notes") != null ? payload.get("notes").toString() : null;
        return ResponseEntity.ok(projectAndInterviewService.advanceMilestone(user.userId(), projectId, idx, notes));
    }

    @GetMapping("/interviews")
    public ResponseEntity<?> listInterviews(HttpServletRequest request) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        return ResponseEntity.ok(projectAndInterviewService.listInterviewSessions(user.userId()));
    }

    @PostMapping("/interviews/start")
    public ResponseEntity<?> startInterview(HttpServletRequest request, @RequestBody Map<String, String> payload) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        return ResponseEntity.ok(projectAndInterviewService.startInterview(
                user.userId(), payload.get("track"), payload.get("difficulty")));
    }

    @PostMapping("/interviews/{sessionId}/answer")
    public ResponseEntity<?> submitInterviewAnswer(
            HttpServletRequest request, @PathVariable Long sessionId, @RequestBody Map<String, String> payload) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        return ResponseEntity.ok(projectAndInterviewService.submitInterviewAnswer(
                user.userId(), sessionId, payload.get("answer")));
    }

    @GetMapping("/insights")
    public ResponseEntity<?> getLearningInsights(HttpServletRequest request) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        return ResponseEntity.ok(projectAndInterviewService.getLearningInsights(user.userId()));
    }

    // ---------- Admin Governance Endpoints ----------

    @GetMapping("/admin/overview")
    public ResponseEntity<?> getAdminOverview(HttpServletRequest request) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        if (!user.isAdmin()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "Admin role required."));
        }
        return ResponseEntity.ok(adminService.getAdminDashboard(user.userId()));
    }

    @PutMapping("/admin/toggles/{key}")
    public ResponseEntity<?> updateToggle(
            HttpServletRequest request, @PathVariable String key, @RequestBody Map<String, Object> payload) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        if (!user.isAdmin()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "Admin role required."));
        }
        boolean enabled = Boolean.parseBoolean(String.valueOf(payload.get("enabled")));
        return ResponseEntity.ok(adminService.updateToggle(user.userId(), key, enabled));
    }

    @PostMapping("/admin/prompt-templates")
    public ResponseEntity<?> upsertPromptTemplate(HttpServletRequest request, @RequestBody Map<String, Object> payload) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        if (!user.isAdmin()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "Admin role required."));
        }
        return ResponseEntity.ok(adminService.upsertPromptTemplate(
                user.userId(),
                String.valueOf(payload.get("templateKey")),
                String.valueOf(payload.get("title")),
                String.valueOf(payload.get("systemPrompt")),
                payload.get("description") != null ? payload.get("description").toString() : "",
                !Boolean.FALSE.equals(payload.get("approved")),
                !Boolean.FALSE.equals(payload.get("active"))
        ));
    }
}

package com.ailearning.tracker.toolsnewsservice.controller;

import com.ailearning.tracker.toolsnewsservice.model.Bookmark;
import com.ailearning.tracker.toolsnewsservice.model.CyberIncident;
import com.ailearning.tracker.toolsnewsservice.repository.BookmarkRepository;
import com.ailearning.tracker.toolsnewsservice.repository.CyberIncidentRepository;
import com.ailearning.tracker.toolsnewsservice.service.CyberIntelligenceService;
import jakarta.persistence.criteria.Predicate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/v1/cyber")
public class CyberIntelligenceController {

    @Autowired
    private CyberIncidentRepository cyberIncidentRepository;

    @Autowired
    private CyberIntelligenceService cyberIntelligenceService;

    @Autowired
    private BookmarkRepository bookmarkRepository;

    @GetMapping("/incidents")
    public ResponseEntity<Page<CyberIncident>> getIncidents(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String dateRange,
            @RequestParam(required = false) String technology,
            @RequestParam(required = false) String industry,
            @RequestParam(required = false) Boolean aiRelated,
            @RequestParam(required = false) String source,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size,
            @RequestParam(defaultValue = "publishedAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction) {

        Specification<CyberIncident> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (category != null && !category.isEmpty() && !category.equalsIgnoreCase("All") && !category.equalsIgnoreCase("Latest Cyber Attack News")) {
                predicates.add(cb.equal(cb.lower(root.get("threatCategory")), category.toLowerCase()));
            }

            if (severity != null && !severity.isEmpty() && !severity.equalsIgnoreCase("All")) {
                predicates.add(cb.equal(cb.lower(root.get("severity")), severity.toLowerCase()));
            }

            if (technology != null && !technology.isEmpty() && !technology.equalsIgnoreCase("All")) {
                predicates.add(cb.like(cb.lower(root.get("affectedTechnology")), "%" + technology.toLowerCase() + "%"));
            }

            if (industry != null && !industry.isEmpty() && !industry.equalsIgnoreCase("All")) {
                predicates.add(cb.like(cb.lower(root.get("affectedIndustry")), "%" + industry.toLowerCase() + "%"));
            }

            if (aiRelated != null) {
                predicates.add(cb.equal(root.get("aiRelated"), aiRelated));
            }

            if (source != null && !source.isEmpty() && !source.equalsIgnoreCase("All")) {
                predicates.add(cb.equal(cb.lower(root.get("source")), source.toLowerCase()));
            }

            if (dateRange != null && !dateRange.isEmpty() && !dateRange.equalsIgnoreCase("All")) {
                LocalDateTime cutoff = null;
                switch (dateRange.toUpperCase()) {
                    case "TODAY":
                    case "24H":
                        cutoff = LocalDateTime.now().minusDays(1);
                        break;
                    case "7D":
                    case "WEEK":
                        cutoff = LocalDateTime.now().minusWeeks(1);
                        break;
                    case "30D":
                    case "MONTH":
                        cutoff = LocalDateTime.now().minusMonths(1);
                        break;
                    case "90D":
                        cutoff = LocalDateTime.now().minusDays(90);
                        break;
                    default:
                        break;
                }
                if (cutoff != null) {
                    predicates.add(cb.greaterThanOrEqualTo(root.get("publishedAt"), cutoff));
                }
            }

            if (search != null && !search.trim().isEmpty()) {
                String pattern = "%" + search.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("headline")), pattern),
                        cb.like(cb.lower(root.get("summary")), pattern),
                        cb.like(cb.lower(root.get("cveIds")), pattern),
                        cb.like(cb.lower(root.get("affectedOrganization")), pattern),
                        cb.like(cb.lower(root.get("affectedTechnology")), pattern),
                        cb.like(cb.lower(root.get("affectedIndustry")), pattern),
                        cb.like(cb.lower(root.get("tags")), pattern)
                ));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        String validSortField = ("cvssScore".equals(sortBy) || "severity".equals(sortBy)) ? sortBy : "publishedAt";
        Sort sort = "asc".equalsIgnoreCase(direction)
                ? Sort.by(validSortField).ascending()
                : Sort.by(validSortField).descending();

        Pageable pageable = PageRequest.of(page, size, sort);
        return ResponseEntity.ok(cyberIncidentRepository.findAll(spec, pageable));
    }

    @GetMapping("/incidents/{id}")
    public ResponseEntity<CyberIncident> getIncidentById(@PathVariable Long id) {
        return cyberIncidentRepository.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/ai-threats")
    public ResponseEntity<List<Map<String, Object>>> getAiThreatLandscape() {
        return ResponseEntity.ok(cyberIntelligenceService.getAiThreatLandscape());
    }

    @GetMapping("/summary")
    public ResponseEntity<Map<String, Object>> getIntelligenceSummary() {
        List<CyberIncident> all = cyberIncidentRepository.findAllByOrderByPublishedAtDesc();
        Map<String, Long> severityCounts = new LinkedHashMap<>();
        for (String sev : Arrays.asList("Critical", "High", "Medium", "Low", "Informational")) {
            severityCounts.put(sev, 0L);
        }
        Map<String, Long> sourceCounts = new LinkedHashMap<>();
        long aiCount = 0;

        for (CyberIncident inc : all) {
            severityCounts.merge(inc.getSeverity(), 1L, Long::sum);
            sourceCounts.merge(inc.getSource(), 1L, Long::sum);
            if (Boolean.TRUE.equals(inc.getAiRelated())) {
                aiCount++;
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalIncidents", all.size());
        result.put("aiRelatedCount", aiCount);
        result.put("severityCounts", severityCounts);
        result.put("sourceCounts", sourceCounts);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/bookmarks")
    public ResponseEntity<List<CyberIncident>> getSavedIncidents(@RequestParam Long userId) {
        List<Bookmark> bookmarks = bookmarkRepository.findByUserIdAndItemType(userId, "CYBER");
        List<CyberIncident> saved = new ArrayList<>();
        for (Bookmark b : bookmarks) {
            cyberIncidentRepository.findById(b.getItemId()).ifPresent(saved::add);
        }
        return ResponseEntity.ok(saved);
    }

    @PostMapping("/incidents/{id}/bookmark")
    public ResponseEntity<Map<String, Object>> toggleBookmark(@PathVariable Long id, @RequestParam Long userId) {
        Optional<Bookmark> existing = bookmarkRepository.findByUserIdAndItemTypeAndItemId(userId, "CYBER", id);
        if (existing.isPresent()) {
            bookmarkRepository.delete(existing.get());
            return ResponseEntity.ok(Map.of("bookmarked", false, "message", "Incident removed from watchlist"));
        } else {
            Bookmark b = Bookmark.builder()
                    .userId(userId)
                    .itemType("CYBER")
                    .itemId(id)
                    .savedAt(LocalDateTime.now())
                    .build();
            bookmarkRepository.save(b);
            return ResponseEntity.ok(Map.of("bookmarked", true, "message", "Incident saved to watchlist"));
        }
    }

    @PostMapping("/sync")
    public ResponseEntity<Map<String, Object>> triggerSync() {
        int newlyIngested = cyberIntelligenceService.syncTrustedFeeds();
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Trusted cybersecurity intelligence feeds synchronized",
                "newlyIngestedCount", newlyIngested
        ));
    }
}

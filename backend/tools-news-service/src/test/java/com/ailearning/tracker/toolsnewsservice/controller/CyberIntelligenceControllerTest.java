package com.ailearning.tracker.toolsnewsservice.controller;

import com.ailearning.tracker.toolsnewsservice.model.Bookmark;
import com.ailearning.tracker.toolsnewsservice.model.CyberIncident;
import com.ailearning.tracker.toolsnewsservice.repository.BookmarkRepository;
import com.ailearning.tracker.toolsnewsservice.repository.CyberIncidentRepository;
import com.ailearning.tracker.toolsnewsservice.service.CyberIntelligenceService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class CyberIntelligenceControllerTest {

    @Mock
    private CyberIncidentRepository cyberIncidentRepository;

    @Mock
    private CyberIntelligenceService cyberIntelligenceService;

    @Mock
    private BookmarkRepository bookmarkRepository;

    @InjectMocks
    private CyberIntelligenceController controller;

    @Test
    public void testGetIncidents() {
        CyberIncident incident = CyberIncident.builder()
                .id(1L)
                .headline("XZ Utils Backdoor Compromise (CVE-2024-3094)")
                .summary("Malicious code inserted into upstream tarballs.")
                .source("CISA")
                .sourceUrl("https://nvd.nist.gov/vuln/detail/CVE-2024-3094")
                .threatCategory("Supply Chain Attacks")
                .severity("Critical")
                .aiRelated(false)
                .publishedAt(LocalDateTime.now())
                .build();

        Page<CyberIncident> page = new PageImpl<>(Collections.singletonList(incident));
        when(cyberIncidentRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(page);

        ResponseEntity<Page<CyberIncident>> response = controller.getIncidents(
                "All", "Critical", "All", "All", "All", null, "CISA", "", 0, 20, "publishedAt", "desc"
        );

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertEquals(1, response.getBody().getTotalElements());
        assertEquals("CISA", response.getBody().getContent().get(0).getSource());
    }

    @Test
    public void testGetAiThreatLandscape() {
        List<Map<String, Object>> mockLandscape = Collections.singletonList(
                Map.of("id", "llm-prompt-injection", "topic", "LLM and Prompt Injection Attacks", "status", "CONFIRMED_INCIDENT")
        );
        when(cyberIntelligenceService.getAiThreatLandscape()).thenReturn(mockLandscape);

        ResponseEntity<List<Map<String, Object>>> response = controller.getAiThreatLandscape();
        assertEquals(200, response.getStatusCode().value());
        assertEquals(1, response.getBody().size());
        assertEquals("CONFIRMED_INCIDENT", response.getBody().get(0).get("status"));
    }

    @Test
    public void testGetIntelligenceSummary() {
        CyberIncident inc1 = CyberIncident.builder().id(1L).severity("Critical").source("CISA").aiRelated(false).build();
        CyberIncident inc2 = CyberIncident.builder().id(2L).severity("High").source("NIST").aiRelated(true).build();
        when(cyberIncidentRepository.findAllByOrderByPublishedAtDesc()).thenReturn(Arrays.asList(inc1, inc2));

        ResponseEntity<Map<String, Object>> response = controller.getIntelligenceSummary();
        assertEquals(200, response.getStatusCode().value());
        assertEquals(2, response.getBody().get("totalIncidents"));
        assertEquals(1L, response.getBody().get("aiRelatedCount"));
    }

    @Test
    public void testToggleBookmark() {
        when(bookmarkRepository.findByUserIdAndItemTypeAndItemId(1L, "CYBER", 5L)).thenReturn(Optional.empty());
        ResponseEntity<Map<String, Object>> response = controller.toggleBookmark(5L, 1L);
        assertEquals(200, response.getStatusCode().value());
        assertEquals(true, response.getBody().get("bookmarked"));
        verify(bookmarkRepository, times(1)).save(any(Bookmark.class));
    }

    @Test
    public void testTriggerSync() {
        when(cyberIntelligenceService.syncTrustedFeeds()).thenReturn(3);
        ResponseEntity<Map<String, Object>> response = controller.triggerSync();
        assertEquals(200, response.getStatusCode().value());
        assertEquals(true, response.getBody().get("success"));
        assertEquals(3, response.getBody().get("newlyIngestedCount"));
    }
}

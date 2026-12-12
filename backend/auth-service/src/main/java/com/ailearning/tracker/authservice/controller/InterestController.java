package com.ailearning.tracker.authservice.controller;

import com.ailearning.tracker.authservice.model.InterestCategory;
import com.ailearning.tracker.authservice.payload.InterestCategoryRequest;
import com.ailearning.tracker.authservice.payload.MessageResponse;
import com.ailearning.tracker.authservice.repository.InterestCategoryRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/v1/interests")
public class InterestController {

    @Autowired
    private InterestCategoryRepository interestCategoryRepository;

    @GetMapping
    public ResponseEntity<List<InterestCategory>> listActiveInterests() {
        return ResponseEntity.ok(interestCategoryRepository.findByActiveTrueOrderByCategoryTypeAscIdAsc());
    }

    @GetMapping("/all")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<InterestCategory>> listAllInterests() {
        return ResponseEntity.ok(interestCategoryRepository.findAllByOrderByCategoryTypeAscIdAsc());
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> createInterest(@RequestBody InterestCategoryRequest request) {
        if (request.getName() == null || request.getName().isBlank()) {
            return ResponseEntity.badRequest().body(new MessageResponse("Interest name is required."));
        }
        String trimmedName = request.getName().trim();
        if (interestCategoryRepository.existsByNameIgnoreCase(trimmedName)) {
            return ResponseEntity.badRequest().body(new MessageResponse("Interest category already exists."));
        }

        InterestCategory category = InterestCategory.builder()
                .name(trimmedName)
                .description(request.getDescription() != null ? request.getDescription().trim() : "")
                .categoryType(normalizeCategoryType(request.getCategoryType()))
                .active(request.getActive() != null ? request.getActive() : true)
                .build();

        return ResponseEntity.ok(interestCategoryRepository.save(category));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> updateInterest(@PathVariable Long id, @RequestBody InterestCategoryRequest request) {
        Optional<InterestCategory> existingOpt = interestCategoryRepository.findById(id);
        if (existingOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        InterestCategory existing = existingOpt.get();
        if (request.getName() != null && !request.getName().isBlank()) {
            String trimmedName = request.getName().trim();
            if (!trimmedName.equalsIgnoreCase(existing.getName())
                    && interestCategoryRepository.existsByNameIgnoreCase(trimmedName)) {
                return ResponseEntity.badRequest().body(new MessageResponse("Another interest with this name already exists."));
            }
            existing.setName(trimmedName);
        }
        if (request.getDescription() != null) {
            existing.setDescription(request.getDescription().trim());
        }
        if (request.getCategoryType() != null && !request.getCategoryType().isBlank()) {
            existing.setCategoryType(normalizeCategoryType(request.getCategoryType()));
        }
        if (request.getActive() != null) {
            existing.setActive(request.getActive());
        }

        return ResponseEntity.ok(interestCategoryRepository.save(existing));
    }

    private String normalizeCategoryType(String raw) {
        if (raw == null || raw.isBlank()) {
            return "AI_LEARNING_TOPICS";
        }
        return raw.trim().toUpperCase().replace(' ', '_');
    }
}

package com.ailearning.tracker.authservice.config;

import com.ailearning.tracker.authservice.model.InterestCategory;
import com.ailearning.tracker.authservice.model.Role;
import com.ailearning.tracker.authservice.model.User;
import com.ailearning.tracker.authservice.repository.InterestCategoryRepository;
import com.ailearning.tracker.authservice.repository.RoleRepository;
import com.ailearning.tracker.authservice.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Ensures core roles (ROLE_USER, ROLE_ADMIN, ROLE_GUEST) and default Admin/User accounts exist on startup,
 * and repairs legacy user rows whose enabled flag may be null after schema migration.
 */
@Component
public class DataInitializer implements CommandLineRunner {

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private InterestCategoryRepository interestCategoryRepository;

    @Override
    @Transactional
    public void run(String... args) {
        Role userRole = ensureRole("ROLE_USER");
        Role adminRole = ensureRole("ROLE_ADMIN");
        ensureRole("ROLE_GUEST");
        seedInterestCategories();

        // Repair any pre-existing accounts where the new enabled/emailVerified columns defaulted to null
        List<User> allUsers = userRepository.findAll();
        for (User existing : allUsers) {
            boolean dirty = false;
            if (existing.getEnabled() == null) {
                existing.setEnabled(true);
                dirty = true;
            }
            if (existing.getEmailVerified() == null) {
                existing.setEmailVerified(true);
                dirty = true;
            }
            if (dirty) {
                userRepository.save(existing);
            }
        }

        Optional<User> existingAdminOpt = userRepository.findByUsername("admin");
        if (existingAdminOpt.isPresent()) {
            User existingAdmin = existingAdminOpt.get();
            Set<Role> roles = existingAdmin.getRoles() != null ? new HashSet<>(existingAdmin.getRoles()) : new HashSet<>();
            roles.add(adminRole);
            roles.add(userRole);
            existingAdmin.setRoles(roles);
            if (existingAdmin.getFirstName() == null) existingAdmin.setFirstName("System");
            if (existingAdmin.getLastName() == null) existingAdmin.setLastName("Admin");
            existingAdmin.setEnabled(true);
            existingAdmin.setEmailVerified(true);
            existingAdmin.setOnboardingDone(true);
            userRepository.save(existingAdmin);
        } else {
            User admin = User.builder()
                    .username("admin")
                    .firstName("System")
                    .lastName("Admin")
                    .email("admin@aitracker.io")
                    .password(passwordEncoder.encode("Admin@1234"))
                    .level(5)
                    .xp(4200)
                    .streak(10)
                    .currentStreak(10)
                    .maxStreak(15)
                    .onboardingDone(true)
                    .enabled(true)
                    .emailVerified(true)
                    .skillLevel("Advanced")
                    .background("Platform Administrator")
                    .learningGoal("AI Systems Architecture")
                    .hoursPerDay(2.0)
                    .learningStyle("hands-on projects")
                    .roles(Set.of(adminRole, userRole))
                    .build();
            userRepository.save(admin);
        }

        if (!userRepository.existsByUsername("AIElora")) {
            User regularUser = User.builder()
                    .username("AIElora")
                    .firstName("Elora")
                    .lastName("Learner")
                    .email("elora@learningai.io")
                    .password(passwordEncoder.encode("User@1234"))
                    .level(2)
                    .xp(1450)
                    .streak(5)
                    .currentStreak(5)
                    .maxStreak(12)
                    .onboardingDone(true)
                    .enabled(true)
                    .emailVerified(true)
                    .skillLevel("Beginner")
                    .background("Software Engineer")
                    .learningGoal("Generative AI Engineer")
                    .hoursPerDay(1.5)
                    .learningStyle("hands-on projects")
                    .roles(Set.of(userRole))
                    .build();
            userRepository.save(regularUser);
        }
    }

    private Role ensureRole(String roleName) {
        return roleRepository.findByName(roleName)
                .orElseGet(() -> roleRepository.save(Role.builder().name(roleName).build()));
    }

    private void seedInterestCategories() {
        List<String[]> seeds = List.of(
            // AI Learning Topics
            new String[]{"Artificial Intelligence Fundamentals", "AI_LEARNING_TOPICS", "Core AI history, principles, and real-world applications."},
            new String[]{"AI Terminology and Concepts", "AI_LEARNING_TOPICS", "Key terms including inference, parameters, tokens, and embeddings."},
            new String[]{"Machine Learning", "AI_LEARNING_TOPICS", "Supervised, unsupervised, and classical ML foundations."},
            new String[]{"Deep Learning", "AI_LEARNING_TOPICS", "Neural networks, backpropagation, and transformer architectures."},
            new String[]{"Generative AI", "AI_LEARNING_TOPICS", "Models that generate text, code, images, and multimodal content."},
            new String[]{"Large Language Models (LLMs)", "AI_LEARNING_TOPICS", "Architecture, capabilities, and fine-tuning of modern LLMs."},
            new String[]{"Prompt Engineering", "AI_LEARNING_TOPICS", "Zero-shot, few-shot, system instructions, and evaluation."},
            new String[]{"Retrieval-Augmented Generation (RAG)", "AI_LEARNING_TOPICS", "Grounding LLM responses with vector search and knowledge bases."},
            new String[]{"AI Agents and Agentic AI", "AI_LEARNING_TOPICS", "Tool calling, planning, memory, and autonomous workflows."},
            new String[]{"Multi-Agent Systems", "AI_LEARNING_TOPICS", "Coordinating specialized collaborating AI agents."},
            new String[]{"AI Automation", "AI_LEARNING_TOPICS", "Automating business and developer workflows with AI."},
            new String[]{"AI Application Development", "AI_LEARNING_TOPICS", "End-to-end engineering of reliable AI-powered software."},
            // Technical Learning Resources
            new String[]{"Markdown (MD) Files and Documentation", "TECHNICAL_LEARNING_RESOURCES", "Structured technical guides, specs, and prompt docs in Markdown."},
            new String[]{"GitHub Copilot", "TECHNICAL_LEARNING_RESOURCES", "AI-assisted coding, refactoring, and test generation workflows."},
            new String[]{"AI Development Tools", "TECHNICAL_LEARNING_RESOURCES", "IDEs, CLI assistants, and evaluation toolkits."},
            new String[]{"Open-Source AI Tools", "TECHNICAL_LEARNING_RESOURCES", "Hugging Face, vLLM, LangChain, and community frameworks."},
            new String[]{"Local LLMs", "TECHNICAL_LEARNING_RESOURCES", "Running private open-weight models directly on your machine."},
            new String[]{"Ollama", "TECHNICAL_LEARNING_RESOURCES", "Local model runtime and CLI for Llama, Gemma, and Qwen."},
            new String[]{"Vector Databases", "TECHNICAL_LEARNING_RESOURCES", "Embeddings storage and semantic search with Chroma, Pinecone, and pgvector."},
            new String[]{"AI APIs and Integrations", "TECHNICAL_LEARNING_RESOURCES", "Integrating Gemini, OpenAI, and Anthropic SDKs into apps."},
            // Learning Modules
            new String[]{"Free Learning Modules", "LEARNING_MODULES", "Zero-cost beginner curriculum, docs, and foundational exercises."},
            new String[]{"Paid Learning Modules", "LEARNING_MODULES", "Deep-dive tracks covering RAG, agents, and production engineering."},
            new String[]{"Hands-on Projects", "LEARNING_MODULES", "Guided end-to-end mini-projects to build your portfolio."},
            new String[]{"Practical Exercises", "LEARNING_MODULES", "Interactive coding and prompt labs with step-by-step hints."},
            new String[]{"Interview Preparation", "LEARNING_MODULES", "AI/ML system design and conceptual interview readiness."},
            new String[]{"Certification Preparation", "LEARNING_MODULES", "Structured readiness for cloud and AI certifications."}
        );

        for (String[] item : seeds) {
            if (!interestCategoryRepository.existsByNameIgnoreCase(item[0])) {
                interestCategoryRepository.save(InterestCategory.builder()
                        .name(item[0])
                        .categoryType(item[1])
                        .description(item[2])
                        .active(true)
                        .build());
            }
        }
    }
}

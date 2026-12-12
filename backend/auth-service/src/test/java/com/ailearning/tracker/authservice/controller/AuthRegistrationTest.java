package com.ailearning.tracker.authservice.controller;

import com.ailearning.tracker.authservice.config.JwtUtils;
import com.ailearning.tracker.authservice.model.*;
import com.ailearning.tracker.authservice.payload.SignupRequest;
import com.ailearning.tracker.authservice.payload.VerifyResetCodeRequest;
import com.ailearning.tracker.authservice.repository.*;
import com.ailearning.tracker.authservice.service.EmailVerificationService;
import com.ailearning.tracker.authservice.service.SignupVerificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.ResponseEntity;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Proxy;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class AuthRegistrationTest {

    private final List<User> users = new ArrayList<>();
    private final List<Role> roles = new ArrayList<>();
    private final List<InterestCategory> interests = new ArrayList<>();
    private final List<UserInterest> userInterests = new ArrayList<>();
    private final List<EmailVerificationToken> tokens = new ArrayList<>();
    private final AtomicLong seq = new AtomicLong(1);

    private AuthController controller;

    @BeforeEach
    void setUp() {
        users.clear();
        roles.clear();
        interests.clear();
        userInterests.clear();
        tokens.clear();

        roles.add(Role.builder().id(1).name("ROLE_USER").build());
        interests.add(InterestCategory.builder()
                .id(10L).name("Generative AI").categoryType("AI_LEARNING_TOPICS").active(true).build());
        interests.add(InterestCategory.builder()
                .id(11L).name("Ollama").categoryType("TECHNICAL_LEARNING_RESOURCES").active(true).build());

        UserRepository userRepo = proxy(UserRepository.class, (m, a) -> switch (m) {
            case "findByEmailIgnoreCase" -> users.stream()
                    .filter(u -> u.getEmail().equalsIgnoreCase(String.valueOf(a[0]))).findFirst();
            case "existsByEmail" -> users.stream()
                    .anyMatch(u -> u.getEmail().equalsIgnoreCase(String.valueOf(a[0])));
            case "existsByUsername" -> users.stream()
                    .anyMatch(u -> u.getUsername().equalsIgnoreCase(String.valueOf(a[0])));
            case "save" -> {
                User u = (User) a[0];
                if (u.getId() == null) u.setId(seq.getAndIncrement());
                users.removeIf(x -> x.getId().equals(u.getId()));
                users.add(u);
                yield u;
            }
            default -> Optional.empty();
        });

        RoleRepository roleRepo = proxy(RoleRepository.class, (m, a) -> switch (m) {
            case "findByName" -> roles.stream().filter(r -> r.getName().equals(a[0])).findFirst();
            case "save" -> a[0];
            default -> Optional.empty();
        });

        InterestCategoryRepository interestRepo = proxy(InterestCategoryRepository.class, (m, a) -> switch (m) {
            case "findAllById" -> {
                Set<Long> reqIds = new HashSet<>();
                for (Object id : (Iterable<?>) a[0]) reqIds.add((Long) id);
                yield interests.stream().filter(i -> reqIds.contains(i.getId())).toList();
            }
            case "findByNameIgnoreCase" -> interests.stream()
                    .filter(i -> i.getName().equalsIgnoreCase(String.valueOf(a[0]))).findFirst();
            default -> List.of();
        });

        UserInterestRepository uiRepo = proxy(UserInterestRepository.class, (m, a) -> switch (m) {
            case "save" -> {
                UserInterest ui = (UserInterest) a[0];
                if (ui.getId() == null) ui.setId(seq.getAndIncrement());
                userInterests.add(ui);
                yield ui;
            }
            default -> List.of();
        });

        EmailVerificationTokenRepository tokenRepo = proxy(EmailVerificationTokenRepository.class, (m, a) -> switch (m) {
            case "invalidateActiveTokensByEmail" -> {
                String em = String.valueOf(a[0]);
                tokens.stream().filter(t -> t.getEmail().equalsIgnoreCase(em)).forEach(t -> t.setUsed(true));
                yield null;
            }
            case "save" -> {
                EmailVerificationToken t = (EmailVerificationToken) a[0];
                if (t.getId() == null) t.setId(seq.getAndIncrement());
                tokens.removeIf(x -> x.getId().equals(t.getId()));
                tokens.add(t);
                yield t;
            }
            case "findTopByEmailIgnoreCaseAndUsedFalseOrderByCreatedAtDesc" -> tokens.stream()
                    .filter(t -> t.getEmail().equalsIgnoreCase(String.valueOf(a[0])) && !Boolean.TRUE.equals(t.getUsed()))
                    .reduce((first, second) -> second);
            default -> Optional.empty();
        });

        ObjectProvider<JavaMailSender> emptyMailProvider = proxy(ObjectProvider.class, (m, a) -> null);
        EmailVerificationService emailService = new EmailVerificationService(emptyMailProvider);
        ReflectionTestUtils.setField(emailService, "frontendUrl", "http://localhost:5173");
        ReflectionTestUtils.setField(emailService, "devPreviewCodeEnabled", true);
        ReflectionTestUtils.setField(emailService, "mailEnabled", false);
        ReflectionTestUtils.setField(emailService, "expirationMinutes", 15);

        SignupVerificationService signupVerificationService = new SignupVerificationService(
                userRepo, tokenRepo, emailService);
        ReflectionTestUtils.setField(signupVerificationService, "expirationMinutes", 15);
        ReflectionTestUtils.setField(signupVerificationService, "devPreviewCodeEnabled", true);

        controller = new AuthController();
        controller.userRepository = userRepo;
        controller.roleRepository = roleRepo;
        controller.encoder = new BCryptPasswordEncoder();
        controller.jwtUtils = new JwtUtils();
        controller.signupVerificationService = signupVerificationService;
        controller.interestCategoryRepository = interestRepo;
        controller.userInterestRepository = uiRepo;
    }

    @Test
    @SuppressWarnings("unchecked")
    void registersUserResolvesInterestsByNameFallbackAndVerifiesEmail() {
        SignupRequest req = new SignupRequest();
        req.setFirstName("Priya");
        req.setLastName("Sharma");
        req.setEmail("priya@example.com");
        req.setPassword("Strong@123");
        req.setConfirmPassword("Strong@123");
        req.setInterestIds(List.of(999L)); // stale/shifted ID from offline cache
        req.setInterestNames(List.of("Generative AI", "Ollama"));

        ResponseEntity<?> res = controller.registerUser(req);
        assertEquals(200, res.getStatusCode().value());

        Map<String, Object> body = (Map<String, Object>) res.getBody();
        assertNotNull(body);
        assertEquals(true, body.get("requiresEmailVerification"));
        String previewCode = (String) body.get("devPreviewCode");
        assertNotNull(previewCode);
        assertEquals(6, previewCode.length());

        assertEquals(1, users.size());
        assertEquals("priya.sharma", users.get(0).getUsername());
        assertNotNull(users.get(0).getCreatedAt());
        assertEquals(2, userInterests.size());
        assertFalse(Boolean.TRUE.equals(users.get(0).getEmailVerified()));

        VerifyResetCodeRequest verifyReq = new VerifyResetCodeRequest();
        verifyReq.setEmail("priya@example.com");
        verifyReq.setCode(previewCode);
        ResponseEntity<?> verifyRes = controller.verifyEmail(verifyReq);
        assertEquals(200, verifyRes.getStatusCode().value());
        assertTrue(Boolean.TRUE.equals(users.get(0).getEmailVerified()));
    }

    @Test
    void rejectsDuplicateEmailPasswordMismatchAndHandlesNonAsciiNames() {
        SignupRequest nonAscii = new SignupRequest();
        nonAscii.setFirstName("...");
        nonAscii.setLastName("!!!");
        nonAscii.setEmail("newlearner@example.com");
        nonAscii.setPassword("Strong@123");
        nonAscii.setConfirmPassword("Strong@123");
        nonAscii.setInterestIds(List.of(10L));

        ResponseEntity<?> okRes = controller.registerUser(nonAscii);
        assertEquals(200, okRes.getStatusCode().value());
        assertEquals("newlearner", users.get(0).getUsername());

        // Duplicate email must fail cleanly with 400
        ResponseEntity<?> dupRes = controller.registerUser(nonAscii);
        assertEquals(400, dupRes.getStatusCode().value());

        // Confirm password mismatch must fail with 400
        SignupRequest mismatch = new SignupRequest();
        mismatch.setFirstName("Test");
        mismatch.setLastName("User");
        mismatch.setEmail("mismatch@example.com");
        mismatch.setPassword("Strong@123");
        mismatch.setConfirmPassword("Other@123");
        mismatch.setInterestIds(List.of(10L));
        assertEquals(400, controller.registerUser(mismatch).getStatusCode().value());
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

package com.ailearning.tracker.authservice.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

class AuthRateLimitFilterTest {

    @Test
    void enforcesRateLimitOnAuthEndpoints() throws Exception {
        AuthRateLimitFilter filter = new AuthRateLimitFilter();
        ReflectionTestUtils.setField(filter, "maxRequestsPerMinute", 2);

        MockHttpServletRequest req1 = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        req1.setRemoteAddr("10.0.0.10");
        MockHttpServletResponse res1 = new MockHttpServletResponse();
        filter.doFilter(req1, res1, new MockFilterChain());
        assertEquals(200, res1.getStatus());

        MockHttpServletRequest req2 = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        req2.setRemoteAddr("10.0.0.10");
        MockHttpServletResponse res2 = new MockHttpServletResponse();
        filter.doFilter(req2, res2, new MockFilterChain());
        assertEquals(200, res2.getStatus());

        MockHttpServletRequest req3 = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        req3.setRemoteAddr("10.0.0.10");
        MockHttpServletResponse res3 = new MockHttpServletResponse();
        filter.doFilter(req3, res3, new MockFilterChain());
        assertEquals(429, res3.getStatus());
        assertTrue(res3.getContentAsString().contains("Too many authentication requests"));
    }

    @Test
    void skipsRateLimitingForNonAuthEndpoints() {
        AuthRateLimitFilter filter = new AuthRateLimitFilter();
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/v1/interests");
        assertTrue(filter.shouldNotFilter(req));
    }
}

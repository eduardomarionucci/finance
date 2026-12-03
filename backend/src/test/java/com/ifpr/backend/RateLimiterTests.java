package com.ifpr.backend;

import com.ifpr.backend.security.RequestRateLimiter;
import com.ifpr.backend.security.AuthRateLimitFilter;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.*;
import static org.junit.jupiter.api.Assertions.*;

class RateLimiterTests {
    @Test void isolatesClientsAndRenewsExpiredWindows() {
        var limiter = new RequestRateLimiter();
        assertTrue(limiter.allow("a", 1, 1000, 0));
        assertFalse(limiter.allow("a", 1, 1000, 999));
        assertTrue(limiter.allow("b", 1, 1000, 999));
        assertTrue(limiter.allow("a", 1, 1000, 1000));
    }
    @Test void sensitiveRouteReturns429AndRetryHeader() throws Exception {
        var filter = new AuthRateLimitFilter(new com.fasterxml.jackson.databind.ObjectMapper().findAndRegisterModules(), true);
        for (int i = 0; i < 6; i++) {
            var request = new MockHttpServletRequest("POST", "/api/v1/auth/forgot-password");
            var response = new MockHttpServletResponse();
            filter.doFilter(request, response, new MockFilterChain());
            assertEquals(i < 5 ? 200 : 429, response.getStatus());
            if (i == 5) assertEquals("300", response.getHeader("Retry-After"));
        }
    }
}

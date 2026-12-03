package com.ifpr.backend.security;

import java.io.IOException;
import java.time.LocalDateTime;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ifpr.backend.exceptions.ResponseError;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.web.filter.OncePerRequestFilter;

public class AuthRateLimitFilter extends OncePerRequestFilter {
    private final ObjectMapper mapper;
    private final RequestRateLimiter limiter = new RequestRateLimiter();
    private final boolean enabled;
    public AuthRateLimitFilter(ObjectMapper mapper, boolean enabled) { this.mapper = mapper; this.enabled = enabled; }
    @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain) throws ServletException, IOException {
        String path = request.getRequestURI();
        boolean sensitive = ("POST".equals(request.getMethod()) && path.startsWith("/api/v1/auth/"))
            || ("PATCH".equals(request.getMethod()) && path.equals("/api/v1/users/me/password"));
        if (enabled && sensitive) {
            boolean recovery = path.endsWith("/forgot-password");
            int seconds = recovery ? 300 : 60;
            if (!limiter.allow(request.getRemoteAddr() + ":" + path, recovery ? 5 : 20, seconds * 1000L, System.currentTimeMillis())) {
                response.setStatus(429); response.setHeader("Retry-After", Integer.toString(seconds));
                response.setHeader("Cache-Control", "no-store"); response.setContentType("application/json;charset=UTF-8");
                mapper.writeValue(response.getOutputStream(), new ResponseError(429, "Muitas tentativas. Aguarde antes de tentar novamente.", LocalDateTime.now()));
                return;
            }
        }
        chain.doFilter(request, response);
    }
}

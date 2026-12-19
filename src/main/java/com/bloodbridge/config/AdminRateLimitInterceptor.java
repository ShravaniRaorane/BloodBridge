package com.bloodbridge.config;

import com.bloodbridge.dto.ErrorResponse;
import com.bloodbridge.security.AuthUser;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

@Component
public class AdminRateLimitInterceptor implements HandlerInterceptor {

    private static final long WINDOW_MILLIS = 60_000;
    private static final int REQUEST_LIMIT = 120;
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper;

    public AdminRateLimitInterceptor(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        String key = rateLimitKey(request);
        long now = System.currentTimeMillis();
        AtomicBoolean allowed = new AtomicBoolean();
        windows.compute(key, (ignored, current) -> {
            if (current == null || now - current.startedAt() >= WINDOW_MILLIS) {
                allowed.set(true);
                return new Window(now, 1);
            }
            if (current.count() < REQUEST_LIMIT) {
                allowed.set(true);
                return new Window(current.startedAt(), current.count() + 1);
            }
            return current;
        });
        if (allowed.get()) {
            return true;
        }

        long retrySeconds = windows.get(key) == null ? 60
                : Math.max(1, (WINDOW_MILLIS - (now - windows.get(key).startedAt()) + 999) / 1000);
        response.setStatus(429);
        response.setHeader("Retry-After", Long.toString(retrySeconds));
        response.setContentType("application/json");
        objectMapper.writeValue(response.getOutputStream(), new ErrorResponse(
                Instant.now(), 429, "Too Many Requests",
                "Admin API rate limit exceeded. Please retry shortly.", null, request.getRequestURI()));
        return false;
    }

    private static String rateLimitKey(HttpServletRequest request) {
        if (request.getUserPrincipal() instanceof Authentication authentication
                && authentication.getPrincipal() instanceof AuthUser user) {
            return user.id().toString();
        }
        return request.getRemoteAddr();
    }

    private record Window(long startedAt, int count) {
    }
}

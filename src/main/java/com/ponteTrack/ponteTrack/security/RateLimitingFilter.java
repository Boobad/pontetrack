package com.ponteTrack.ponteTrack.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Pare-feu applicatif de limitation de débit (Rate Limiting) par adresse IP :
 * - Limite stricte sur /api/auth/** (anti-brute-force)
 * - Limite globale sur /api/** (anti-abus / anti-DDoS applicatif)
 */
@Component
public class RateLimitingFilter extends OncePerRequestFilter {

    private static final long WINDOW_MS = 60_000L;
    private static final int MAX_TRACKED_KEYS = 20_000;

    @Value("${app.security.rate-limit.auth-requests-per-minute:10}")
    private int authLimitPerMinute;

    @Value("${app.security.rate-limit.api-requests-per-minute:120}")
    private int apiLimitPerMinute;

    private final Map<String, WindowCounter> counters = new ConcurrentHashMap<>();

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        // Ignorer les pré-requêtes CORS OPTIONS
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        String path = request.getRequestURI();
        boolean isAuthEndpoint = path != null && path.startsWith("/api/auth/");
        int limit = isAuthEndpoint ? authLimitPerMinute : apiLimitPerMinute;

        String clientIp = ClientIpResolver.resolve(request);
        String key = (isAuthEndpoint ? "AUTH:" : "API:") + clientIp;

        long now = System.currentTimeMillis();
        if (counters.size() > MAX_TRACKED_KEYS) {
            counters.entrySet().removeIf(e -> now - e.getValue().windowStart > WINDOW_MS);
        }

        WindowCounter counter = counters.compute(key, (k, existing) -> {
            if (existing == null || now - existing.windowStart >= WINDOW_MS) {
                return new WindowCounter(now);
            }
            existing.count.incrementAndGet();
            return existing;
        });

        int currentCount = counter.count.get();
        int remaining = Math.max(0, limit - currentCount);
        response.setHeader("X-RateLimit-Limit", String.valueOf(limit));
        response.setHeader("X-RateLimit-Remaining", String.valueOf(remaining));

        if (currentCount > limit) {
            long retryAfterSeconds = Math.max(1L, (WINDOW_MS - (now - counter.windowStart)) / 1000L);
            response.setHeader("Retry-After", String.valueOf(retryAfterSeconds));
            SecurityJsonWriter.writeError(
                    response,
                    request,
                    429,
                    "Trop de requêtes",
                    "Limite de requêtes atteinte. Veuillez réessayer dans " + retryAfterSeconds + " seconde(s)."
            );
            return;
        }

        filterChain.doFilter(request, response);
    }

    private static final class WindowCounter {
        final long windowStart;
        final AtomicInteger count = new AtomicInteger(1);

        WindowCounter(long windowStart) {
            this.windowStart = windowStart;
        }
    }
}

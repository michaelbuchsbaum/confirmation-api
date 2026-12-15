package com.example.confirmations.web;

import com.example.confirmations.config.ChaosProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Week 4: makes the API deliberately unreliable so you can prove the gateway copes.
 * When chaos.enabled=true, a share of /api requests (chaos.error-rate) gets one of:
 * a 503, a 429 with Retry-After, or a slow response. The rest pass through normally.
 * Created in SecurityConfig rather than as a @Component, so it runs inside the security chain only.
 */
@Slf4j
public class ChaosFilter extends OncePerRequestFilter {

    private final ChaosProperties properties;

    public ChaosFilter(ChaosProperties properties) {
        this.properties = properties;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !properties.enabled() || !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        if (random.nextDouble() >= properties.errorRate()) {
            chain.doFilter(request, response);
            return;
        }
        switch (random.nextInt(3)) {
            case 0 -> {
                log.warn("CHAOS: returning 503 for {} {}", request.getMethod(), request.getRequestURI());
                reject(response, 503, "Service unavailable (chaos)");
            }
            case 1 -> {
                log.warn("CHAOS: returning 429 for {} {}", request.getMethod(), request.getRequestURI());
                response.setHeader("Retry-After", "2");
                reject(response, 429, "Too many requests (chaos)");
            }
            default -> {
                log.warn("CHAOS: delaying {} {} by {}", request.getMethod(), request.getRequestURI(),
                        properties.delay());
                sleep();
                chain.doFilter(request, response);
            }
        }
    }

    private void sleep() {
        try {
            Thread.sleep(properties.delay());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void reject(HttpServletResponse response, int status, String detail) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.getWriter().write("""
                {"type":"about:blank","title":"Chaos","status":%d,"detail":"%s"}""".formatted(status, detail));
    }
}

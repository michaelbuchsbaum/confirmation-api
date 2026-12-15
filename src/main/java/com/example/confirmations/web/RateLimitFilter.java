package com.example.confirmations.web;

import com.example.confirmations.config.RateLimitProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Week 4: at most rate-limit.per-minute requests per OAuth2 client per calendar minute
 * (a "fixed window" limiter). Over the limit: 429 with Retry-After = seconds until the next minute.
 * The client is identified by the token's azp ("authorized party") claim, which Keycloak sets
 * to the client ID. In-memory, so it works for one instance; several instances would need Redis or similar.
 */
@Slf4j
public class RateLimitFilter extends OncePerRequestFilter {

    private final RateLimitProperties properties;
    private final Clock clock;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    public RateLimitFilter(RateLimitProperties properties) {
        this(properties, Clock.systemUTC());
    }

    RateLimitFilter(RateLimitProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return properties.perMinute() <= 0 || !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String clientId = clientId();
        if (clientId == null) {             // unauthenticated: the security rules will reject it anyway
            chain.doFilter(request, response);
            return;
        }
        long epochSecond = clock.instant().getEpochSecond();
        long minute = epochSecond / 60;
        Window window = windows.compute(clientId, (id, current) ->
                current == null || current.minute() != minute ? new Window(minute, 1) : current.increment());

        if (window.count() > properties.perMinute()) {
            long retryAfter = 60 - (epochSecond % 60);
            log.info("Rate limit exceeded for client {}; retry after {}s", clientId, retryAfter);
            response.setStatus(429);
            response.setHeader("Retry-After", String.valueOf(retryAfter));
            response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            response.getWriter().write("""
                    {"type":"about:blank","title":"Too Many Requests","status":429,\
                    "detail":"Limit is %d requests per minute"}""".formatted(properties.perMinute()));
            return;
        }
        chain.doFilter(request, response);
    }

    private static String clientId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jwtAuth) {
            String azp = jwtAuth.getToken().getClaimAsString("azp");
            return azp != null ? azp : jwtAuth.getToken().getClaimAsString("client_id");
        }
        return null;
    }

    private record Window(long minute, int count) {
        Window increment() {
            return new Window(minute, count + 1);
        }
    }
}

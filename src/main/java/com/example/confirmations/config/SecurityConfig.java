package com.example.confirmations.config;

import com.example.confirmations.web.ChaosFilter;
import com.example.confirmations.web.RateLimitFilter;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.oauth2.server.resource.web.access.BearerTokenAccessDeniedHandler;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;

import java.io.IOException;

/**
 * The API is an OAuth2 resource server: every request to /api/** needs a valid JWT from Keycloak,
 * with the right scope. Token signature, issuer, expiry and audience are checked by Spring Security
 * using the settings under spring.security.oauth2.resourceserver in application.properties.
 */
@Configuration
public class SecurityConfig {

    private static final String API = "/api/v1/confirmations/**";
    private static final String READ = "SCOPE_confirmations:read";
    private static final String WRITE = "SCOPE_confirmations:write";

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, ChaosProperties chaos,
                                            RateLimitProperties rateLimit) throws Exception {
        http
                // Bearer tokens aren't sent automatically by browsers, so CSRF protection isn't needed.
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health/**", "/actuator/info").permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers("/h2-console/**").permitAll()   // only active when H2_CONSOLE_ENABLED=true
                        .requestMatchers(HttpMethod.GET, API, "/api/v1/confirmations").hasAuthority(READ)
                        .requestMatchers(HttpMethod.POST, API, "/api/v1/confirmations").hasAuthority(WRITE)
                        .requestMatchers(HttpMethod.PATCH, API).hasAuthority(WRITE)
                        .anyRequest().denyAll())
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(Customizer.withDefaults())
                        .authenticationEntryPoint(problemEntryPoint())
                        .accessDeniedHandler(problemAccessDeniedHandler()))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(problemEntryPoint())
                        .accessDeniedHandler(problemAccessDeniedHandler()))
                // The H2 console runs in frames from the same origin.
                .headers(h -> h.frameOptions(f -> f.sameOrigin()))
                // Week 4: after authentication, so both filters know which client is calling.
                .addFilterAfter(new RateLimitFilter(rateLimit), BearerTokenAuthenticationFilter.class)
                .addFilterAfter(new ChaosFilter(chaos), RateLimitFilter.class);
        return http.build();
    }

    /** 401: keeps the standard WWW-Authenticate header and adds a Problem Details body. */
    private static AuthenticationEntryPoint problemEntryPoint() {
        BearerTokenAuthenticationEntryPoint standard = new BearerTokenAuthenticationEntryPoint();
        return (request, response, ex) -> {
            standard.commence(request, response, ex);
            writeProblem(response, 401, "Unauthorized", "A valid access token is required");
        };
    }

    /** 403: the token is valid but lacks the scope or counterparty this request needs. */
    private static AccessDeniedHandler problemAccessDeniedHandler() {
        BearerTokenAccessDeniedHandler standard = new BearerTokenAccessDeniedHandler();
        return (request, response, ex) -> {
            standard.handle(request, response, ex);
            writeProblem(response, 403, "Forbidden", "The access token doesn't allow this request");
        };
    }

    private static void writeProblem(HttpServletResponse response, int status, String title, String detail)
            throws IOException {
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.getWriter().write("""
                {"type":"about:blank","title":"%s","status":%d,"detail":"%s"}""".formatted(title, status, detail));
    }
}

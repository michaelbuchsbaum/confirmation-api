/**
 * Configuration.
 *
 * TODO (Week 2, Wednesday), after uncommenting the resource-server starter in pom.xml:
 *  add a SecurityConfig class with a SecurityFilterChain bean that
 *   - makes sessions stateless,
 *   - requires SCOPE_confirmations:read for GET and SCOPE_confirmations:write for POST and PATCH,
 *   - leaves /actuator/health, /swagger-ui/** and /v3/api-docs/** open,
 *   - enables .oauth2ResourceServer(o -> o.jwt(Customizer.withDefaults())).
 *
 * TODO (Week 4, Monday): ChaosFilter (enabled by chaos.enabled) and per-client rate limiting.
 */
package com.example.confirmations.config;

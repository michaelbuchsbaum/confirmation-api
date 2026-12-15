package com.example.confirmations.api;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

/**
 * Fake access tokens for MockMvc tests. jwt() skips signature checking, so tests run without
 * Keycloak; we only choose the claims and scopes the token would carry.
 */
public final class TestTokens {

    private TestTokens() {
    }

    /** Bank A's gateway: read and write. */
    public static RequestPostProcessor bankA() {
        return token("BANK_A", "bank-a-gateway", "confirmations:read", "confirmations:write");
    }

    /** Bank B's gateway: read only. */
    public static RequestPostProcessor bankBReadOnly() {
        return token("BANK_B", "bank-b-gateway", "confirmations:read");
    }

    /** Write scope for Bank B, to test that banks can't see each other's data. */
    public static RequestPostProcessor bankBReadWrite() {
        return token("BANK_B", "bank-b-gateway", "confirmations:read", "confirmations:write");
    }

    /** A valid token with no counterparty claim: a Keycloak configuration mistake. */
    public static RequestPostProcessor noCounterparty() {
        return token(null, "misconfigured-client", "confirmations:read", "confirmations:write");
    }

    public static RequestPostProcessor token(String counterparty, String clientId, String... scopes) {
        SimpleGrantedAuthority[] authorities = java.util.Arrays.stream(scopes)
                .map(scope -> new SimpleGrantedAuthority("SCOPE_" + scope))
                .toArray(SimpleGrantedAuthority[]::new);
        return jwt()
                .jwt(token -> {
                    token.claim("azp", clientId);
                    if (counterparty != null) {
                        token.claim("counterparty", counterparty);
                    }
                })
                .authorities(authorities);
    }
}

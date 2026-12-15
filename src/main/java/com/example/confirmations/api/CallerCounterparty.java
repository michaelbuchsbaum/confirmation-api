package com.example.confirmations.api;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;

/** Reads the caller's bank from the access token. The request body is never trusted for this. */
final class CallerCounterparty {

    static final String CLAIM = "counterparty";

    private CallerCounterparty() {
    }

    /** A valid token without the claim is a configuration problem in Keycloak, so the answer is 403. */
    static String of(Jwt jwt) {
        String counterparty = jwt.getClaimAsString(CLAIM);
        if (counterparty == null || counterparty.isBlank()) {
            throw new AccessDeniedException("Access token has no counterparty claim");
        }
        return counterparty;
    }
}

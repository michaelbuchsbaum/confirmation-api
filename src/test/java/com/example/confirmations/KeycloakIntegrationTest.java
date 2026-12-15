package com.example.confirmations;

import dasniko.testcontainers.keycloak.KeycloakContainer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.keycloak.admin.client.resource.ClientsResource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.testcontainers.DockerClientFactory;

import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Week 4, Thursday: end to end with a real Keycloak in Docker, using the realm in keycloak/realm-export.json.
 * Gets genuine tokens with client credentials and calls the API with them, so signature, issuer,
 * audience, scopes and the counterparty claim are all checked for real.
 * Skipped automatically when Docker isn't running.
 */
@SpringBootTest
@AutoConfigureMockMvc
class KeycloakIntegrationTest {

    private static final String REALM = "fx-confirmations";
    private static KeycloakContainer keycloak;

    @Autowired
    MockMvc mvc;

    @BeforeAll
    static void startKeycloak() {
        Assumptions.assumeTrue(DockerClientFactory.instance().isDockerAvailable(), "Docker is not running");
        keycloak = new KeycloakContainer("quay.io/keycloak/keycloak:26.7.5")
                .withRealmImportFile("/keycloak/realm-export.json");
        keycloak.start();
    }

    @AfterAll
    static void stopKeycloak() {
        if (keycloak != null) {
            keycloak.stop();
        }
    }

    @DynamicPropertySource
    static void issuer(DynamicPropertyRegistry registry) {
        registry.add("spring.security.oauth2.resourceserver.jwt.issuer-uri",
                () -> keycloak.getAuthServerUrl() + "/realms/" + REALM);
    }

    @Test
    void bankACanCreateWithARealToken() throws Exception {
        String token = accessToken("bank-a-gateway");

        mvc.perform(post("/api/v1/confirmations")
                        .header("Authorization", "Bearer " + token)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tradeRef":"KC-1","tradeDate":"2026-12-14","valueDate":"2026-12-16",
                                 "currencyPair":"EURUSD","side":"BUY","notional":1000000,"rate":1.08,
                                 "settlementAccount":"NOSTRO-USD-001"}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.counterparty").value("BANK_A"));
    }

    @Test
    void bankBsReadOnlyTokenCannotCreate() throws Exception {
        String token = accessToken("bank-b-gateway");

        mvc.perform(get("/api/v1/confirmations").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/confirmations")
                        .header("Authorization", "Bearer " + token)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void aTamperedTokenIsRejected() throws Exception {
        String token = accessToken("bank-a-gateway");
        String tampered = token.substring(0, token.length() - 4) + "AAAA";   // breaks the signature

        mvc.perform(get("/api/v1/confirmations").header("Authorization", "Bearer " + tampered))
                .andExpect(status().isUnauthorized());
    }

    /** Client credentials flow, exactly as the gateway does it. The secret is read from Keycloak's admin API. */
    private static String accessToken(String clientId) {
        ClientsResource clients = keycloak.getKeycloakAdminClient().realm(REALM).clients();
        String internalId = clients.findByClientId(clientId).getFirst().getId();
        String secret = clients.get(internalId).getSecret().getValue();

        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", clientId);
        form.add("client_secret", secret);

        Map<?, ?> response = RestClient.create()
                .post()
                .uri(keycloak.getAuthServerUrl() + "/realms/" + REALM + "/protocol/openid-connect/token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(Map.class);
        return (String) response.get("access_token");
    }
}

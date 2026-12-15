package com.example.confirmations.api;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.UUID;

import static com.example.confirmations.api.TestTokens.bankA;
import static com.example.confirmations.api.TestTokens.bankBReadOnly;
import static com.example.confirmations.api.TestTokens.bankBReadWrite;
import static com.example.confirmations.api.TestTokens.noCounterparty;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests the API through HTTP, with the real controller, service, security rules and H2 database.
 * Tokens are faked with jwt() (see TestTokens), so Keycloak isn't needed.
 * Each test uses its own trade reference, so tests don't interfere with each other.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ConfirmationApiTest {

    private static final String URL = "/api/v1/confirmations";

    @Autowired
    MockMvc mvc;

    // ---------------------------------------------------------------- create

    @Nested
    class Create {

        @Test
        void returns201WithLocationAndBody() throws Exception {
            mvc.perform(post(URL).with(bankA())
                            .header("Idempotency-Key", key())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body("CR-1", "5000000.00")))
                    .andExpect(status().isCreated())
                    .andExpect(header().string("Location", org.hamcrest.Matchers.containsString(URL + "/")))
                    .andExpect(jsonPath("$.id").exists())
                    .andExpect(jsonPath("$.tradeRef").value("CR-1"))
                    .andExpect(jsonPath("$.counterparty").value("BANK_A"))
                    .andExpect(jsonPath("$.status").value("RECEIVED"))
                    .andExpect(jsonPath("$.version").doesNotExist());
        }

        @Test
        void counterpartyComesFromTheTokenNotTheBody() throws Exception {
            String bodyClaimingToBeBankB = body("CR-2", "100.00").replace("{", "{\"counterparty\":\"BANK_B\",");

            mvc.perform(post(URL).with(bankA())
                            .header("Idempotency-Key", key())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(bodyClaimingToBeBankB))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.counterparty").value("BANK_A"));
        }

        @Test
        void sameKeyAndBodyReturnsTheOriginalWith200() throws Exception {
            String key = key();
            String first = create(bankA(), key, body("CR-3", "1000.00"));

            mvc.perform(post(URL).with(bankA())
                            .header("Idempotency-Key", key)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body("CR-3", "1000.00")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(first));
        }

        @Test
        void sameKeyWithDifferentBodyReturns422() throws Exception {
            String key = key();
            create(bankA(), key, body("CR-4", "1000.00"));

            mvc.perform(post(URL).with(bankA())
                            .header("Idempotency-Key", key)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body("CR-4", "2000.00")))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.title").value("Idempotency-Key reused"));
        }

        @Test
        void sameTradeRefWithANewKeyReturns409() throws Exception {
            create(bankA(), key(), body("CR-5", "1000.00"));

            mvc.perform(post(URL).with(bankA())
                            .header("Idempotency-Key", key())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body("CR-5", "1000.00")))
                    .andExpect(status().isConflict());
        }

        @Test
        void missingIdempotencyKeyReturns400() throws Exception {
            mvc.perform(post(URL).with(bankA())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body("CR-6", "1000.00")))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void invalidFieldsReturn400WithEachError() throws Exception {
            String invalid = """
                    {"tradeRef":"CR-7","tradeDate":"2026-12-14","valueDate":"2026-12-10",
                     "currencyPair":"eurusd","side":"BUY","notional":-5,"rate":1.1,"settlementAccount":"A"}""";

            mvc.perform(post(URL).with(bankA())
                            .header("Idempotency-Key", key())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(invalid))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.title").value("Validation failed"))
                    .andExpect(jsonPath("$.errors", hasSize(3)));   // currencyPair, notional, value date rule
        }

        @Test
        void malformedJsonReturns400() throws Exception {
            mvc.perform(post(URL).with(bankA())
                            .header("Idempotency-Key", key())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{not json"))
                    .andExpect(status().isBadRequest());
        }
    }

    // ---------------------------------------------------------------- security

    @Nested
    class Security {

        @Test
        void noTokenReturns401() throws Exception {
            mvc.perform(get(URL))
                    .andExpect(status().isUnauthorized())
                    .andExpect(header().exists("WWW-Authenticate"));
        }

        @Test
        void readOnlyTokenCannotCreate() throws Exception {
            mvc.perform(post(URL).with(bankBReadOnly())
                            .header("Idempotency-Key", key())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body("SEC-1", "1000.00")))
                    .andExpect(status().isForbidden());
        }

        @Test
        void readOnlyTokenCanList() throws Exception {
            mvc.perform(get(URL).with(bankBReadOnly()))
                    .andExpect(status().isOk());
        }

        @Test
        void tokenWithoutCounterpartyClaimReturns403() throws Exception {
            mvc.perform(get(URL).with(noCounterparty()))
                    .andExpect(status().isForbidden());
        }

        @Test
        void anotherBanksConfirmationIsNotFound() throws Exception {
            String id = create(bankA(), key(), body("SEC-2", "1000.00"));

            mvc.perform(get(URL + "/" + id).with(bankBReadOnly()))
                    .andExpect(status().isNotFound());
            mvc.perform(post(URL + "/" + id + "/cancel").with(bankBReadWrite()))
                    .andExpect(status().isNotFound());
        }

        @Test
        void healthAndApiDocsAreOpen() throws Exception {
            mvc.perform(get("/actuator/health")).andExpect(status().isOk());
            mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
        }
    }

    // ---------------------------------------------------------------- read

    @Nested
    class Read {

        @Test
        void getsOneById() throws Exception {
            String id = create(bankA(), key(), body("RD-1", "1000.00"));

            mvc.perform(get(URL + "/" + id).with(bankA()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.tradeRef").value("RD-1"));
        }

        @Test
        void unknownIdReturns404ProblemDetails() throws Exception {
            mvc.perform(get(URL + "/" + UUID.randomUUID()).with(bankA()))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.status").value(404))
                    .andExpect(jsonPath("$.type", endsWith("/not-found")));
        }

        @Test
        void listsOnlyTheCallersConfirmationsWithPaging() throws Exception {
            create(bankBReadWrite(), key(), body("RD-B1", "1000.00"));
            create(bankBReadWrite(), key(), body("RD-B2", "1000.00"));

            mvc.perform(get(URL).param("size", "1").with(bankBReadOnly()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content", hasSize(1)))
                    .andExpect(jsonPath("$.content[0].counterparty").value("BANK_B"))
                    .andExpect(jsonPath("$.size").value(1))
                    .andExpect(jsonPath("$.totalElements").value(2));
        }

        @Test
        void filtersByStatus() throws Exception {
            String id = create(bankA(), key(), body("RD-2", "1000.00"));
            mvc.perform(post(URL + "/" + id + "/cancel").with(bankA())).andExpect(status().isOk());

            MvcResult result = mvc.perform(get(URL).param("status", "CANCELLED").param("size", "100").with(bankA()))
                    .andExpect(status().isOk())
                    .andReturn();

            assertThat(result.getResponse().getContentAsString()).contains("RD-2").doesNotContain("RECEIVED");
        }

        @Test
        void invalidStatusFilterReturns400() throws Exception {
            mvc.perform(get(URL).param("status", "NOPE").with(bankA()))
                    .andExpect(status().isBadRequest());
        }
    }

    // ---------------------------------------------------------------- amend and cancel

    @Nested
    class Change {

        @Test
        void amendChangesOnlyTheGivenFields() throws Exception {
            String id = create(bankA(), key(), body("CH-1", "1000.00"));

            mvc.perform(patch(URL + "/" + id).with(bankA())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"settlementAccount\":\"NEW-ACCOUNT\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.settlementAccount").value("NEW-ACCOUNT"))
                    .andExpect(jsonPath("$.notional").value(1000.00));
        }

        @Test
        void emptyAmendReturns400() throws Exception {
            String id = create(bankA(), key(), body("CH-2", "1000.00"));

            mvc.perform(patch(URL + "/" + id).with(bankA())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void cancelThenAmendOrCancelAgainReturns409() throws Exception {
            String id = create(bankA(), key(), body("CH-3", "1000.00"));

            mvc.perform(post(URL + "/" + id + "/cancel").with(bankA()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("CANCELLED"));

            mvc.perform(patch(URL + "/" + id).with(bankA())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"notional\":2000}"))
                    .andExpect(status().isConflict());

            mvc.perform(post(URL + "/" + id + "/cancel").with(bankA()))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.title").value("Confirmation is in the wrong state"));
        }
    }

    // ---------------------------------------------------------------- helpers

    private String create(RequestPostProcessor token, String key, String body) throws Exception {
        MvcResult result = mvc.perform(post(URL).with(token)
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        String json = result.getResponse().getContentAsString();
        return json.replaceAll(".*\"id\":\"([^\"]+)\".*", "$1");
    }

    private static String key() {
        return UUID.randomUUID().toString();
    }

    private static String body(String tradeRef, String notional) {
        return """
                {"tradeRef":"%s","tradeDate":"2026-12-14","valueDate":"2026-12-16","currencyPair":"EURUSD",
                 "side":"BUY","notional":%s,"rate":1.08425,"settlementAccount":"NOSTRO-USD-001"}"""
                .formatted(tradeRef, notional);
    }
}

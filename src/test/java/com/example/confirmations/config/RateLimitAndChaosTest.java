package com.example.confirmations.config;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static com.example.confirmations.api.TestTokens.token;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Week 4 filters, each with its own settings. */
class RateLimitAndChaosTest {

    @Nested
    @SpringBootTest(properties = "rate-limit.per-minute=2")
    @AutoConfigureMockMvc
    class RateLimit {

        @Autowired
        MockMvc mvc;

        @Test
        void thirdRequestInAMinuteGets429WithRetryAfter() throws Exception {
            var client = token("BANK_A", "rate-limit-test-client", "confirmations:read");

            mvc.perform(get("/api/v1/confirmations").with(client)).andExpect(status().isOk());
            mvc.perform(get("/api/v1/confirmations").with(client)).andExpect(status().isOk());
            mvc.perform(get("/api/v1/confirmations").with(client))
                    .andExpect(status().isTooManyRequests())
                    .andExpect(header().exists("Retry-After"));

            // Limits are per client: another client is unaffected.
            mvc.perform(get("/api/v1/confirmations").with(token("BANK_A", "other-client", "confirmations:read")))
                    .andExpect(status().isOk());
        }
    }

    @Nested
    @SpringBootTest(properties = {"chaos.enabled=true", "chaos.error-rate=1.0", "chaos.delay=10ms"})
    @AutoConfigureMockMvc
    class Chaos {

        @Autowired
        MockMvc mvc;

        @Test
        void everyRequestIsDisturbedWhenTheRateIsOne() throws Exception {
            var client = token("BANK_A", "chaos-test-client", "confirmations:read");
            boolean sawFailure = false;
            for (int i = 0; i < 20; i++) {
                int status = mvc.perform(get("/api/v1/confirmations").with(client)).andReturn().getResponse().getStatus();
                // A "slow" response still succeeds; the other two outcomes are 503 and 429.
                org.assertj.core.api.Assertions.assertThat(status).isIn(200, 429, 503);
                sawFailure |= status != 200;
            }
            org.assertj.core.api.Assertions.assertThat(sawFailure).isTrue();
        }

        @Test
        void healthIsNeverDisturbed() throws Exception {
            for (int i = 0; i < 10; i++) {
                mvc.perform(get("/actuator/health")).andExpect(status().isOk());
            }
        }
    }
}

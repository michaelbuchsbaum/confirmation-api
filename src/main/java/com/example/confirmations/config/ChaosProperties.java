package com.example.confirmations.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * Week 4 failure injection, bound from chaos.* in application.properties.
 *
 * @param enabled   off by default; turn on with CHAOS_ENABLED=true
 * @param errorRate share of API requests to disturb, from 0.0 to 1.0
 * @param delay     how long a "slow response" waits
 */
@ConfigurationProperties("chaos")
public record ChaosProperties(
        @DefaultValue("false") boolean enabled,
        @DefaultValue("0.2") double errorRate,
        @DefaultValue("3s") Duration delay) {
}

package com.example.confirmations.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Week 4 per-client rate limit, bound from rate-limit.* in application.properties.
 *
 * @param perMinute requests allowed per client per minute; 0 turns the limit off
 */
@ConfigurationProperties("rate-limit")
public record RateLimitProperties(@DefaultValue("60") int perMinute) {
}

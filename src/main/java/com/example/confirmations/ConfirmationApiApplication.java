package com.example.confirmations;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@ConfigurationPropertiesScan   // picks up ChaosProperties and RateLimitProperties
@EnableScheduling              // for IdempotencyCleanup
public class ConfirmationApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(ConfirmationApiApplication.class, args);
    }
}

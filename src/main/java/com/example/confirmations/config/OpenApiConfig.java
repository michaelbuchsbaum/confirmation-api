package com.example.confirmations.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI description shown at /swagger-ui.html. The "Authorize" button there accepts
 * an access token (copy one from Postman) so you can call the secured endpoints.
 */
@Configuration
@OpenAPIDefinition(
        info = @Info(title = "FX Confirmation API", version = "v1",
                description = "Submit and query FX trade confirmations. Requires an OAuth2 access token."),
        security = @SecurityRequirement(name = "bearer"))
@SecurityScheme(name = "bearer", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class OpenApiConfig {
}

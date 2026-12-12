# Confirmation API

OAuth2-secured REST API for FX trade confirmations (Spring Boot 4.2, Java 21). It **hosts** the API and
validates JWTs issued by Keycloak. Its partner project, `counterparty-gateway`, calls it as Bank A.

| Service | Port |
|---|---|
| Keycloak | 8080 |
| Confirmation API (this project) | 8081 |
| Counterparty Gateway (separate project) | 8082 |

> Skeleton project: the classes contain TODOs tied to the 5-week plan.

This project also holds the shared setup: `keycloak/realm-export.json`, `docker-compose.yml` and the Postman collection.

## Open in IntelliJ

1. **File > Open**, select this folder's `pom.xml`, choose **Open as Project**.
2. **File > Project Structure > Project**: set the SDK to 21.
3. Run `ConfirmationApiApplication`, then open http://localhost:8081/actuator/health.

## Week by week

- **Week 1:** Build the API without security. Swagger UI: http://localhost:8081/swagger-ui.html
- **Week 2:** `docker compose up -d keycloak` (imports the realm). Uncomment the resource-server starter in
  `pom.xml` and the `spring.security.oauth2.resourceserver` lines in `application.properties`.
- **Week 4:** Build images for both projects (`mvn spring-boot:build-image` in each), uncomment the app
  services in `docker-compose.yml`, then `docker compose up`.

## Secrets

Copy `.env.example` to `.env` for Docker Compose. `.env` is in `.gitignore`.

## Postman

Import `postman/fx-confirmations.postman_collection.json`. Put the Bank A secret in the **current value**
of `bankAClientSecret` (current values aren't shared or exported).

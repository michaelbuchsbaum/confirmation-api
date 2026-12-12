package com.example.confirmations.api;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for confirmations. See "Endpoints" in the project specification.
 *
 * TODO (Week 1, Wednesday):
 *  - POST   /confirmations              -> 201 Created + Location header (requires Idempotency-Key, Thursday)
 *  - GET    /confirmations/{id}         -> 200, or 404
 *  - GET    /confirmations?status=&tradeDate=&page=&size= -> one page of results (use Pageable)
 *  - PATCH  /confirmations/{id}         -> 200, or 409 when status is not RECEIVED
 *  - POST   /confirmations/{id}/cancel  -> 200, or 409 when already cancelled
 *
 * TODO (Week 2, Thursday): take the counterparty from the token
 *  (@AuthenticationPrincipal Jwt jwt -> jwt.getClaimAsString("counterparty")), never from the request body.
 */
@RestController
@RequestMapping("/api/v1/confirmations")
public class ConfirmationController {
}

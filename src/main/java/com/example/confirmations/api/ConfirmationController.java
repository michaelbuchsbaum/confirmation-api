package com.example.confirmations.api;

import com.example.confirmations.domain.Confirmation;
import com.example.confirmations.domain.ConfirmationService;
import com.example.confirmations.domain.ConfirmationStatus;
import com.example.confirmations.domain.CreateResult;
import com.example.confirmations.idempotency.RequestHash;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.time.LocalDate;
import java.util.UUID;

/**
 * REST endpoints for confirmations. The controller only converts between API records and the
 * entity; the rules live in ConfirmationService and the Confirmation entity.
 * Scopes are enforced in SecurityConfig; the counterparty comes from the token.
 */
@Tag(name = "Confirmations")
@RestController
@RequestMapping("/api/v1/confirmations")
@RequiredArgsConstructor
public class ConfirmationController {

    public static final String IDEMPOTENCY_KEY = "Idempotency-Key";
    private static final int MAX_KEY_LENGTH = 100;

    private final ConfirmationService confirmationService;

    @Operation(summary = "Submit a confirmation",
            description = "Send the same Idempotency-Key on every retry. A repeat with the same body "
                    + "returns the original confirmation with 200; the same key with a different body returns 422.")
    @ApiResponse(responseCode = "201", description = "Created")
    @ApiResponse(responseCode = "200", description = "Repeat of an earlier request; nothing new was created")
    @ApiResponse(responseCode = "400", description = "Invalid request")
    @ApiResponse(responseCode = "409", description = "This trade reference was already submitted with another key")
    @ApiResponse(responseCode = "422", description = "Idempotency-Key reused with a different body")
    @PostMapping
    public ResponseEntity<ConfirmationResponse> create(
            @AuthenticationPrincipal Jwt jwt,
            @Parameter(description = "Unique per business operation, e.g. a UUID")
            @RequestHeader(IDEMPOTENCY_KEY) String idempotencyKey,
            @Valid @RequestBody CreateConfirmationRequest request) {

        // Checked by hand: a Bean Validation annotation on this parameter would switch Spring to
        // method-level validation and change the error response for body validation failures.
        if (idempotencyKey.isBlank() || idempotencyKey.length() > MAX_KEY_LENGTH) {
            throw new IllegalArgumentException(IDEMPOTENCY_KEY + " must be 1 to " + MAX_KEY_LENGTH + " characters");
        }
        String counterparty = CallerCounterparty.of(jwt);
        Confirmation confirmation = new Confirmation(
                request.tradeRef(), counterparty, request.tradeDate(), request.valueDate(),
                request.currencyPair(), request.side(), request.notional(), request.rate(),
                request.settlementAccount());

        CreateResult result = confirmationService.create(
                counterparty, idempotencyKey, RequestHash.of(request), confirmation);
        ConfirmationResponse body = ConfirmationResponse.from(result.confirmation());

        if (result.replayed()) {
            return ResponseEntity.ok(body);
        }
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(body.id())
                .toUri();
        return ResponseEntity.created(location).body(body);
    }

    @Operation(summary = "Get one confirmation",
            description = "Returns 404 both when the ID doesn't exist and when it belongs to another bank.")
    @GetMapping("/{id}")
    public ConfirmationResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return ConfirmationResponse.from(confirmationService.get(CallerCounterparty.of(jwt), id));
    }

    @Operation(summary = "List your confirmations",
            description = "Optional filters by status and trade date. Paged: ?page=0&size=20&sort=tradeDate,desc")
    @GetMapping
    public ConfirmationPage list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) ConfirmationStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tradeDate,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return ConfirmationPage.from(
                confirmationService.search(CallerCounterparty.of(jwt), status, tradeDate, pageable));
    }

    @Operation(summary = "Correct a confirmation", description = "Only while its status is RECEIVED; otherwise 409.")
    @PatchMapping("/{id}")
    public ConfirmationResponse amend(@AuthenticationPrincipal Jwt jwt,
                                      @PathVariable UUID id,
                                      @Valid @RequestBody AmendConfirmationRequest request) {
        return ConfirmationResponse.from(confirmationService.amend(
                CallerCounterparty.of(jwt), id,
                request.notional(), request.rate(), request.valueDate(), request.settlementAccount()));
    }

    @Operation(summary = "Cancel a confirmation", description = "Cancelling twice returns 409.")
    @PostMapping("/{id}/cancel")
    public ConfirmationResponse cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return ConfirmationResponse.from(confirmationService.cancel(CallerCounterparty.of(jwt), id));
    }
}

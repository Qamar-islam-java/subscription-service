package com.crescent.subscription_service.controller;

import com.crescent.subscription_service.service.AuthClient;
import com.crescent.subscription_service.service.SubscriptionService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;

@RestController
@RequestMapping("/api/subscriptions")
public class SubscriptionController {
    private final AuthClient auth;
    private final SubscriptionService subscriptions;

    public SubscriptionController(AuthClient auth, SubscriptionService subscriptions) {
        this.auth = auth;
        this.subscriptions = subscriptions;
    }

    @GetMapping("/rollout")
    public SubscriptionService.RolloutStatus rollout(@RequestHeader(value = "Authorization", required = false) String authorization) {
        auth.requireMaster(authorization);
        return subscriptions.rolloutStatus();
    }

    @PostMapping("/rollout")
    public SubscriptionService.RolloutStatus initialize(@RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody(required = false) RolloutRequest request) {
        auth.requireMaster(authorization);
        return subscriptions.initialize(auth.tenantIds(authorization), request != null && request.acknowledgeLegacy());
    }

    @GetMapping("/tenants/{tenantId}")
    public SubscriptionService.Status status(@PathVariable Long tenantId,
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        AuthClient.Identity identity = auth.identity(authorization);
        if (!identity.isMaster() && !tenantId.equals(identity.tenantId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot access another tenant's subscription");
        }
        if (identity.isMaster() && !auth.tenantIds(authorization).contains(tenantId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Tenant not found");
        }
        return subscriptions.status(tenantId);
    }

    @PostMapping("/tenants/{tenantId}/renew")
    public SubscriptionService.Status renew(@PathVariable Long tenantId,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody RenewalRequest request) {
        auth.requireMaster(authorization);
        if (!auth.tenantIds(authorization).contains(tenantId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Tenant not found");
        }
        return subscriptions.renew(tenantId, request.expectedExpiresAt());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> concurrentUpdate() {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ErrorResponse("Subscription changed. Refresh and try again."));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ErrorResponse> responseStatus(ResponseStatusException error) {
        return ResponseEntity.status(error.getStatusCode()).body(new ErrorResponse(error.getReason()));
    }

    public record RolloutRequest(boolean acknowledgeLegacy) {}
    public record RenewalRequest(Instant expectedExpiresAt) {}
    public record ErrorResponse(String message) {}
}

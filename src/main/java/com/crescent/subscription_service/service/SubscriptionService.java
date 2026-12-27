package com.crescent.subscription_service.service;

import com.crescent.subscription_service.model.SubscriptionRollout;
import com.crescent.subscription_service.model.TenantEntitlement;
import com.crescent.subscription_service.repository.SubscriptionRolloutRepository;
import com.crescent.subscription_service.repository.SubscriptionRepository;
import com.crescent.subscription_service.repository.TenantEntitlementRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;

@Service
public class SubscriptionService {
    private final TenantEntitlementRepository entitlements;
    private final SubscriptionRolloutRepository rollouts;
    private final SubscriptionRepository legacySubscriptions;
    private final Clock clock;

    public SubscriptionService(TenantEntitlementRepository entitlements,
            SubscriptionRolloutRepository rollouts, SubscriptionRepository legacySubscriptions, Clock clock) {
        this.entitlements = entitlements;
        this.rollouts = rollouts;
        this.legacySubscriptions = legacySubscriptions;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public RolloutStatus rolloutStatus() {
        long legacyCount = legacySubscriptions.count();
        return rollouts.findById(1L)
                .map(rollout -> new RolloutStatus(true, rollout.getStartedAt(), legacyCount))
                .orElse(new RolloutStatus(false, null, legacyCount));
    }

    @Transactional
    public RolloutStatus initialize(List<Long> tenantIds, boolean acknowledgeLegacy) {
        long legacyCount = legacySubscriptions.count();
        var existing = rollouts.findById(1L);
        if (existing.isPresent()) {
            return new RolloutStatus(true, existing.get().getStartedAt(), legacyCount);
        }
        if (legacyCount > 0 && !acknowledgeLegacy) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Legacy subscription records exist and are not automatically imported. Review them before initialization.");
        }
        Instant now = now();
        Instant expiry = plusMonth(now);
        rollouts.saveAndFlush(new SubscriptionRollout(now));
        entitlements.saveAllAndFlush(tenantIds.stream().distinct()
                .map(id -> new TenantEntitlement(id, expiry)).toList());
        return new RolloutStatus(true, now, legacyCount);
    }

    @Transactional(readOnly = true)
    public Status status(Long tenantId) {
        requireRollout();
        return toStatus(tenantId, entitlements.findById(tenantId).map(TenantEntitlement::getExpiresAt).orElse(null));
    }

    @Transactional
    public Status renew(Long tenantId, Instant expectedExpiresAt) {
        requireRollout();
        TenantEntitlement entitlement = entitlements.findForUpdate(tenantId).orElse(null);
        Instant current = entitlement == null ? null : entitlement.getExpiresAt();
        if (!Objects.equals(current, expectedExpiresAt)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Subscription changed. Refresh and try again.");
        }
        Instant now = now();
        Instant expiry = plusMonth(current != null && current.isAfter(now) ? current : now);
        if (entitlement == null) {
            entitlement = new TenantEntitlement(tenantId, expiry);
        } else {
            entitlement.setExpiresAt(expiry);
        }
        entitlements.saveAndFlush(entitlement);
        return toStatus(tenantId, expiry);
    }

    private void requireRollout() {
        if (!rollouts.existsById(1L)) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Subscription rollout has not been initialized");
        }
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }

    private Instant plusMonth(Instant date) {
        return date.atZone(ZoneOffset.UTC).plusMonths(1).toInstant();
    }

    private Status toStatus(Long tenantId, Instant expiry) {
        return new Status(tenantId, expiry != null && now().isBefore(expiry), expiry);
    }

    public record Status(Long tenantId, boolean active, Instant expiresAt) {}
    public record RolloutStatus(boolean initialized, Instant startedAt, long legacyCount) {}
}

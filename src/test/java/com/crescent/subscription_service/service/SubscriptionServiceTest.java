package com.crescent.subscription_service.service;

import com.crescent.subscription_service.model.SubscriptionRollout;
import com.crescent.subscription_service.model.TenantEntitlement;
import com.crescent.subscription_service.repository.SubscriptionRolloutRepository;
import com.crescent.subscription_service.repository.SubscriptionRepository;
import com.crescent.subscription_service.repository.TenantEntitlementRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class SubscriptionServiceTest {
    private final TenantEntitlementRepository entitlements = mock(TenantEntitlementRepository.class);
    private final SubscriptionRolloutRepository rollouts = mock(SubscriptionRolloutRepository.class);
    private final SubscriptionRepository legacy = mock(SubscriptionRepository.class);
    private final Instant now = Instant.parse("2026-01-31T12:00:00Z");
    private SubscriptionService service;

    @BeforeEach
    void setUp() {
        service = new SubscriptionService(entitlements, rollouts, legacy, Clock.fixed(now, ZoneOffset.UTC));
    }

    @Test
    void initializesExistingTenantsForOneCalendarMonth() {
        var result = service.initialize(List.of(1L, 2L), false);
        assertEquals(now, result.startedAt());
        verify(rollouts).saveAndFlush(any(SubscriptionRollout.class));
        verify(entitlements).saveAllAndFlush(argThat(items -> {
            var list = (List<TenantEntitlement>) items;
            return list.size() == 2 && list.stream().allMatch(item ->
                    item.getExpiresAt().equals(Instant.parse("2026-02-28T12:00:00Z")));
        }));
    }

    @Test
    void repeatedInitializationDoesNotGrantMoreTime() {
        when(rollouts.findById(1L)).thenReturn(Optional.of(new SubscriptionRollout(now.minusSeconds(60))));
        assertEquals(now.minusSeconds(60), service.initialize(List.of(1L), false).startedAt());
        verifyNoInteractions(entitlements);
    }

    @Test
    void requiresAcknowledgementOfLegacyRecords() {
        when(legacy.count()).thenReturn(1L);
        var error = assertThrows(ResponseStatusException.class, () -> service.initialize(List.of(1L), false));
        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verifyNoInteractions(entitlements);
        verify(rollouts, never()).saveAndFlush(any());
    }

    @Test
    void requiresInitialization() {
        var error = assertThrows(ResponseStatusException.class, () -> service.status(1L));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, error.getStatusCode());
    }

    @Test
    void expiryIsExclusive() {
        when(rollouts.existsById(1L)).thenReturn(true);
        when(entitlements.findById(1L)).thenReturn(Optional.of(new TenantEntitlement(1L, now)));
        assertFalse(service.status(1L).active());
    }

    @Test
    void earlyRenewalExtendsExpiryAndStaleRetryIsRejected() {
        when(rollouts.existsById(1L)).thenReturn(true);
        Instant expiry = Instant.parse("2026-02-15T12:00:00Z");
        var entitlement = new TenantEntitlement(1L, expiry);
        when(entitlements.findForUpdate(1L)).thenReturn(Optional.of(entitlement));
        assertEquals(Instant.parse("2026-03-15T12:00:00Z"), service.renew(1L, expiry).expiresAt());
        var error = assertThrows(ResponseStatusException.class, () -> service.renew(1L, expiry));
        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
    }

    @Test
    void expiredSubscriptionRenewsFromNow() {
        when(rollouts.existsById(1L)).thenReturn(true);
        Instant expiry = now.minusSeconds(1);
        when(entitlements.findForUpdate(1L)).thenReturn(Optional.of(new TenantEntitlement(1L, expiry)));
        assertEquals(Instant.parse("2026-02-28T12:00:00Z"), service.renew(1L, expiry).expiresAt());
    }
}

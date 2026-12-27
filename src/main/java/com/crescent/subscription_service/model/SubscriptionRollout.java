package com.crescent.subscription_service.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;

@Entity
@Table(name = "subscription_rollout")
public class SubscriptionRollout {
    @Id
    private Long id;
    @Version
    private Long version;
    private Instant startedAt;

    protected SubscriptionRollout() {}

    public SubscriptionRollout(Instant startedAt) {
        this.id = 1L;
        this.startedAt = startedAt;
    }

    public Instant getStartedAt() { return startedAt; }
}

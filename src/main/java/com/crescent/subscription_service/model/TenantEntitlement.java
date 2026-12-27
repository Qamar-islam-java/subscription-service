package com.crescent.subscription_service.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;

@Entity
@Table(name = "tenant_entitlements")
public class TenantEntitlement {
    @Id
    private Long tenantId;
    @Version
    private Long version;
    private Instant expiresAt;

    protected TenantEntitlement() {}

    public TenantEntitlement(Long tenantId, Instant expiresAt) {
        this.tenantId = tenantId;
        this.expiresAt = expiresAt;
    }

    public Long getTenantId() { return tenantId; }
    public Instant getExpiresAt() { return expiresAt; }
    public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }
}

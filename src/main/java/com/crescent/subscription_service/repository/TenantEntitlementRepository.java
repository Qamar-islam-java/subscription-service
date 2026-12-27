package com.crescent.subscription_service.repository;

import com.crescent.subscription_service.model.TenantEntitlement;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface TenantEntitlementRepository extends JpaRepository<TenantEntitlement, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT entitlement FROM TenantEntitlement entitlement WHERE entitlement.tenantId = :tenantId")
    Optional<TenantEntitlement> findForUpdate(@Param("tenantId") Long tenantId);
}

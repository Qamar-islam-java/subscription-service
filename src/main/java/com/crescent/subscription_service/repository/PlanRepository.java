
package com.crescent.subscription_service.repository;

import com.crescent.subscription_service.model.SubscriptionPlan;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlanRepository extends JpaRepository<SubscriptionPlan,Long> {
}

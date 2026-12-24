
package com.crescent.subscription_service.repository;

import com.crescent.subscription_service.model.Subscription;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubscriptionRepository extends JpaRepository<Subscription,Long> {
}

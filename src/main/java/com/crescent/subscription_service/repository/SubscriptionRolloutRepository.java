package com.crescent.subscription_service.repository;

import com.crescent.subscription_service.model.SubscriptionRollout;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubscriptionRolloutRepository extends JpaRepository<SubscriptionRollout, Long> {}

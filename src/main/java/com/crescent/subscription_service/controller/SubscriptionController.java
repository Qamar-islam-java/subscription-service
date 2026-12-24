package com.crescent.subscription_service.controller;

import com.crescent.subscription_service.model.Subscription;
import com.crescent.subscription_service.repository.SubscriptionRepository;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import org.springframework.beans.factory.annotation.Autowired;

@RestController
@RequestMapping("/subscriptions")
public class SubscriptionController {

    @Autowired
    private SubscriptionRepository repo;

    @PostMapping
    public void createSubscription(@RequestParam String tenantId, @RequestParam Long planId){
        Subscription sub = new Subscription();
        sub.setTenantId(tenantId);
        sub.setPlanId(planId);
        sub.setStartDate(LocalDate.now());
        sub.setEndDate(LocalDate.now().plusMonths(1));
        sub.setStatus("ACTIVE");
        repo.save(sub);
    }
}
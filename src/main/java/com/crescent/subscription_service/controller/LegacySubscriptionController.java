package com.crescent.subscription_service.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/subscriptions")
public class LegacySubscriptionController {
    @PostMapping
    public void create() {
        throw new ResponseStatusException(HttpStatus.GONE, "Use the master subscription renewal endpoint.");
    }
}

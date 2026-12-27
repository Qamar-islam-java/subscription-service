package com.crescent.subscription_service;

import com.crescent.subscription_service.model.Subscription;
import com.crescent.subscription_service.repository.SubscriptionRepository;
import com.crescent.subscription_service.repository.SubscriptionRolloutRepository;
import com.crescent.subscription_service.repository.TenantEntitlementRepository;
import com.crescent.subscription_service.service.AuthClient;
import com.crescent.subscription_service.service.SubscriptionService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:subscriptiontest;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "eureka.client.enabled=false",
        "spring.cloud.discovery.enabled=false"
})
@AutoConfigureMockMvc
class SubscriptionIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired SubscriptionService service;
    @Autowired TenantEntitlementRepository entitlements;
    @Autowired SubscriptionRolloutRepository rollouts;
    @Autowired SubscriptionRepository legacy;
    @MockitoBean AuthClient auth;

    @BeforeEach
    void setUp() {
        entitlements.deleteAll();
        rollouts.deleteAll();
        legacy.deleteAll();
        when(auth.tenantIds("Bearer master")).thenReturn(List.of(1L, 2L));
        when(auth.identity("Bearer tenant")).thenReturn(new AuthClient.Identity(1L, List.of("ROLE_NURSE")));
    }

    @Test
    void rolloutAndRenewalPersistAndRejectStaleRetries() throws Exception {
        String rolloutBody = mvc.perform(post("/api/subscriptions/rollout")
                        .header("Authorization", "Bearer master")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.initialized").value(true))
                .andReturn().getResponse().getContentAsString();
        Instant startedAt = Instant.parse(mapper.readTree(rolloutBody).get("startedAt").asText());
        String statusBody = mvc.perform(get("/api/subscriptions/tenants/1")
                        .header("Authorization", "Bearer tenant"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(true))
                .andReturn().getResponse().getContentAsString();
        Instant expiry = Instant.parse(mapper.readTree(statusBody).get("expiresAt").asText());
        assertEquals(startedAt.atZone(ZoneOffset.UTC).plusMonths(1).toInstant(), expiry);
        String request = mapper.writeValueAsString(java.util.Map.of("expectedExpiresAt", expiry.toString()));
        String renewedBody = mvc.perform(post("/api/subscriptions/tenants/1/renew")
                        .header("Authorization", "Bearer master").contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertEquals(expiry.atZone(ZoneOffset.UTC).plusMonths(1).toInstant(),
                Instant.parse(mapper.readTree(renewedBody).get("expiresAt").asText()));
        mvc.perform(post("/api/subscriptions/tenants/1/renew")
                        .header("Authorization", "Bearer master").contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isConflict());
        mvc.perform(get("/api/subscriptions/tenants/2").header("Authorization", "Bearer tenant"))
                .andExpect(status().isForbidden());
    }

    @Test
    void legacyRecordsRequireExplicitAcknowledgement() throws Exception {
        Subscription old = new Subscription();
        old.setTenantId("1");
        legacy.saveAndFlush(old);
        mvc.perform(post("/api/subscriptions/rollout").header("Authorization", "Bearer master")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isConflict());
        assertEquals(0, rollouts.count());
        mvc.perform(post("/api/subscriptions/rollout").header("Authorization", "Bearer master")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"acknowledgeLegacy\":true}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.legacyCount").value(1));
        assertEquals(1, legacy.count());
    }

    @Test
    void nonMasterCannotInitialize() throws Exception {
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "Master access required"))
                .when(auth).requireMaster("Bearer tenant");
        mvc.perform(post("/api/subscriptions/rollout").header("Authorization", "Bearer tenant")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        assertEquals(0, rollouts.count());
    }

    @Test
    void concurrentRenewalsCannotGrantTwoMonths() throws Exception {
        service.initialize(List.of(1L), false);
        Instant original = service.status(1L).expiresAt();
        CountDownLatch start = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var first = executor.submit(() -> renewAfter(start, original));
            var second = executor.submit(() -> renewAfter(start, original));
            start.countDown();
            List<Integer> results = List.of(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS));
            assertTrue(results.contains(200));
            assertTrue(results.contains(409));
            assertEquals(original.atZone(ZoneOffset.UTC).plusMonths(1).toInstant(), service.status(1L).expiresAt());
        } finally {
            executor.shutdownNow();
        }
    }

    private int renewAfter(CountDownLatch start, Instant original) throws InterruptedException {
        start.await();
        try {
            service.renew(1L, original);
            return 200;
        } catch (ResponseStatusException error) {
            return error.getStatusCode().value();
        }
    }
}

package com.crescent.subscription_service.service;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Component
public class AuthClient {
    private final RestTemplate client;

    public AuthClient(RestTemplate client) {
        this.client = client;
    }

    public Identity identity(String authorization) {
        Identity identity = get("/api/auth/subscription/identity", authorization, new ParameterizedTypeReference<>() {});
        if (identity.tenantId() == null || identity.roles() == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Invalid authentication service response");
        }
        return identity;
    }

    public void requireMaster(String authorization) {
        if (!identity(authorization).isMaster()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Master access required");
        }
    }

    public List<Long> tenantIds(String authorization) {
        return get("/api/auth/subscription/tenant-ids", authorization, new ParameterizedTypeReference<>() {});
    }

    private <T> T get(String path, String authorization, ParameterizedTypeReference<T> type) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.AUTHORIZATION, authorization);
        try {
            ResponseEntity<T> response = client.exchange("http://AUTH-SERVICE" + path,
                    HttpMethod.GET, new HttpEntity<>(headers), type);
            if (response.getBody() == null) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Empty authentication service response");
            }
            return response.getBody();
        } catch (HttpClientErrorException error) {
            if (error.getStatusCode().value() == 401 || error.getStatusCode().value() == 403) {
                throw new ResponseStatusException(HttpStatus.valueOf(error.getStatusCode().value()),
                        "Authentication or authorization failed", error);
            }
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Authentication service unavailable", error);
        } catch (RestClientException error) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Authentication service unavailable", error);
        }
    }

    public record Identity(Long tenantId, List<String> roles) {
        public boolean isMaster() { return roles.contains("ROLE_MASTER"); }
    }
}

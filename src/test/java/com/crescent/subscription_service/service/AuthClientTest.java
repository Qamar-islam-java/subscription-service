package com.crescent.subscription_service.service;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class AuthClientTest {
    @Test
    void verifiesBearerIdentityWithAuthService() {
        RestTemplate template = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.createServer(template);
        server.expect(requestTo("http://AUTH-SERVICE/api/auth/subscription/identity"))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer token"))
                .andRespond(withSuccess("{\"tenantId\":5,\"roles\":[\"ROLE_MASTER\"],\"subdomain\":\"clinic\"}", MediaType.APPLICATION_JSON));
        AuthClient.Identity identity = new AuthClient(template).identity("Bearer token");
        assertEquals(5L, identity.tenantId());
        assertTrue(identity.isMaster());
        server.verify();
    }

    @Test
    void rejectsNonMasterAndMissingCredentials() {
        RestTemplate template = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.createServer(template);
        server.expect(requestTo("http://AUTH-SERVICE/api/auth/subscription/identity"))
                .andRespond(withSuccess("{\"tenantId\":5,\"roles\":[\"ROLE_ADMIN\"]}", MediaType.APPLICATION_JSON));
        AuthClient client = new AuthClient(template);
        assertEquals(HttpStatus.FORBIDDEN,
                assertThrows(ResponseStatusException.class, () -> client.requireMaster("Bearer token")).getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED,
                assertThrows(ResponseStatusException.class, () -> client.identity(null)).getStatusCode());
        server.verify();
    }
}

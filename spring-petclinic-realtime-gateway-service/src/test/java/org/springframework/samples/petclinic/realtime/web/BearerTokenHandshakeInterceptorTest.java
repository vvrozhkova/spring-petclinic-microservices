package org.springframework.samples.petclinic.realtime.web;

import java.net.URI;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.samples.petclinic.auth.AuthDefaults;
import org.springframework.samples.petclinic.auth.AuthPrincipal;
import org.springframework.samples.petclinic.auth.PetclinicRole;
import org.springframework.samples.petclinic.auth.TokenService;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class BearerTokenHandshakeInterceptorTest {

    private final TokenService tokenService = new TokenService("test-secret", Duration.ofMinutes(30));
    private final BearerTokenHandshakeInterceptor interceptor = new BearerTokenHandshakeInterceptor(tokenService);
    private final TextWebSocketHandler handler = new TextWebSocketHandler();

    @Test
    void shouldAuthenticateWithAuthorizationHeader() {
        AuthPrincipal vet = new AuthPrincipal("jamescarter", PetclinicRole.VET, 1, "James", "Carter");
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(tokenService.issue(vet));
        ServerHttpRequest request = mock(ServerHttpRequest.class);
        given(request.getHeaders()).willReturn(headers);
        given(request.getURI()).willReturn(URI.create("/ws"));
        ServerHttpResponse response = mock(ServerHttpResponse.class);
        Map<String, Object> attributes = new HashMap<>();

        boolean accepted = interceptor.beforeHandshake(request, response, handler, attributes);

        assertTrue(accepted);
        AuthPrincipal principal = assertInstanceOf(AuthPrincipal.class,
            attributes.get(AuthDefaults.PRINCIPAL_ATTRIBUTE));
        assertEquals("jamescarter", principal.username());
        assertEquals(1, principal.vetId());
    }

    @Test
    void shouldAuthenticateWithTokenQueryParameter() {
        ServerHttpRequest request = mock(ServerHttpRequest.class);
        given(request.getHeaders()).willReturn(new HttpHeaders());
        given(request.getURI()).willReturn(
            URI.create("/ws?token=" + tokenService.issue(AuthPrincipal.admin())));
        ServerHttpResponse response = mock(ServerHttpResponse.class);
        Map<String, Object> attributes = new HashMap<>();

        boolean accepted = interceptor.beforeHandshake(request, response, handler, attributes);

        assertTrue(accepted);
        AuthPrincipal principal = assertInstanceOf(AuthPrincipal.class,
            attributes.get(AuthDefaults.PRINCIPAL_ATTRIBUTE));
        assertEquals(PetclinicRole.ADMIN, principal.role());
    }

    @Test
    void shouldRejectMissingOrInvalidToken() {
        ServerHttpRequest missingTokenRequest = mock(ServerHttpRequest.class);
        given(missingTokenRequest.getHeaders()).willReturn(new HttpHeaders());
        given(missingTokenRequest.getURI()).willReturn(URI.create("/ws"));
        ServerHttpResponse response = mock(ServerHttpResponse.class);
        Map<String, Object> attributes = new HashMap<>();

        boolean accepted = interceptor.beforeHandshake(missingTokenRequest, response, handler, attributes);

        assertFalse(accepted);
        verify(response).setStatusCode(HttpStatus.UNAUTHORIZED);
        assertFalse(attributes.containsKey(AuthDefaults.PRINCIPAL_ATTRIBUTE));

        ServerHttpRequest invalidTokenRequest = mock(ServerHttpRequest.class);
        given(invalidTokenRequest.getHeaders()).willReturn(new HttpHeaders());
        given(invalidTokenRequest.getURI()).willReturn(URI.create("/ws?token=invalid.token"));
        ServerHttpResponse invalidResponse = mock(ServerHttpResponse.class);
        boolean invalidAccepted = interceptor.beforeHandshake(
            invalidTokenRequest, invalidResponse, handler, attributes);

        assertFalse(invalidAccepted);
        verify(invalidResponse).setStatusCode(HttpStatus.UNAUTHORIZED);
    }
}

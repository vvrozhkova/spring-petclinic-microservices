package org.springframework.samples.petclinic.realtime.web;

import java.util.Map;
import java.util.Optional;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.samples.petclinic.auth.AuthDefaults;
import org.springframework.samples.petclinic.auth.AuthPrincipal;
import org.springframework.samples.petclinic.auth.BearerTokens;
import org.springframework.samples.petclinic.auth.TokenService;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Authenticates WebSocket handshakes using the bearer token from either the
 * Authorization header or the {@code token} query parameter.
 */
@Component
public class BearerTokenHandshakeInterceptor implements HandshakeInterceptor {

    private static final String TOKEN_QUERY_PARAM = "token";

    private final TokenService tokenService;

    public BearerTokenHandshakeInterceptor(TokenService tokenService) {
        this.tokenService = tokenService;
    }

    @Override
    public boolean beforeHandshake(
        ServerHttpRequest request,
        ServerHttpResponse response,
        WebSocketHandler wsHandler,
        Map<String, Object> attributes) {
        String token = BearerTokens.fromHeader(request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION));
        if (token == null || token.isBlank()) {
            token = UriComponentsBuilder.fromUri(request.getURI())
                .build()
                .getQueryParams()
                .getFirst(TOKEN_QUERY_PARAM);
        }
        Optional<AuthPrincipal> principal = token == null || token.isBlank()
            ? Optional.empty()
            : tokenService.verify(token);
        if (principal.isEmpty()) {
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }
        attributes.put(AuthDefaults.PRINCIPAL_ATTRIBUTE, principal.get());
        return true;
    }

    @Override
    public void afterHandshake(
        ServerHttpRequest request,
        ServerHttpResponse response,
        WebSocketHandler wsHandler,
        Exception exception) {
        // No state to release after the handshake.
    }
}

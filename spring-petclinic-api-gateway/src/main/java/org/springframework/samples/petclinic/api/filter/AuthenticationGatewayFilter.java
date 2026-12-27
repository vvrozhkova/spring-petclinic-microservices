package org.springframework.samples.petclinic.api.filter;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.samples.petclinic.auth.AuthPrincipal;
import org.springframework.samples.petclinic.auth.BearerTokens;
import org.springframework.samples.petclinic.auth.TokenService;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Verifies bearer tokens at the API boundary and forwards the token downstream.
 */
@Component
public class AuthenticationGatewayFilter implements GlobalFilter, Ordered {

    private static final String LOGIN_PATH = "/api/vet/auth/login";
    private static final String REALTIME_PREFIX = "/api/realtime/";

    private final TokenService tokenService;

    public AuthenticationGatewayFilter(TokenService tokenService) {
        this.tokenService = tokenService;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getPath().pathWithinApplication().value();
        if (!path.startsWith("/api/")
            || HttpMethod.OPTIONS.equals(request.getMethod())
            || (LOGIN_PATH.equals(path) && HttpMethod.POST.equals(request.getMethod()))) {
            return chain.filter(exchange);
        }

        String token = BearerTokens.fromHeader(request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION));
        boolean fromQuery = false;
        if (token == null && (path.equals(REALTIME_PREFIX + "ws") || path.startsWith(REALTIME_PREFIX))) {
            token = request.getQueryParams().getFirst("token");
            fromQuery = token != null;
        }
        Optional<AuthPrincipal> principal = token == null || token.isBlank()
            ? Optional.empty()
            : tokenService.verify(token);
        if (principal.isEmpty()) {
            return unauthorized(exchange);
        }

        ServerHttpRequest.Builder mutated = request.mutate();
        if (fromQuery) {
            mutated.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        return chain.filter(exchange.mutate().request(mutated.build()).build());
    }

    private static Mono<Void> unauthorized(ServerWebExchange exchange) {
        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        byte[] body = "{\"error\":\"unauthorized\",\"message\":\"Authentication required.\"}"
            .getBytes(StandardCharsets.UTF_8);
        DataBuffer buffer = exchange.getResponse().bufferFactory().wrap(body);
        return exchange.getResponse().writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 20;
    }
}

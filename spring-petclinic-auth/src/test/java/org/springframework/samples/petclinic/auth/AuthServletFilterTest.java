package org.springframework.samples.petclinic.auth;

import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiPredicate;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthServletFilterTest {

    private static final TokenService TOKEN_SERVICE =
        new TokenService("test-secret", Duration.ofMinutes(30));

    private final AuthPrincipal admin = AuthPrincipal.admin();
    private final AuthPrincipal vet = new AuthPrincipal("jamescarter", PetclinicRole.VET, 1, "James", "Carter");

    private final TestFilter filter = new TestFilter(TOKEN_SERVICE, (principal, request) -> principal.isAdmin());

    @Test
    void allowsPublicPathsWithoutToken() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/auth/login");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean invoked = new AtomicBoolean();
        FilterChain chain = (req, res) -> invoked.set(true);

        filter.doFilter(request, response, chain);

        assertTrue(invoked.get());
        assertEquals(200, response.getStatus());
        assertNullPrincipal(request);
    }

    @Test
    void rejectsProtectedRequestWithoutToken() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/owners");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean invoked = new AtomicBoolean();
        FilterChain chain = (req, res) -> invoked.set(true);

        filter.doFilter(request, response, chain);

        assertFalse(invoked.get());
        assertEquals(401, response.getStatus());
        assertTrue(response.getContentAsString().contains("\"error\":\"unauthorized\""));
    }

    @Test
    void authenticatesBearerTokenAndSetsPrincipalAttribute() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/owners");
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_SERVICE.issue(admin));
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean invoked = new AtomicBoolean();
        final AuthPrincipal[] principalSeen = new AuthPrincipal[1];
        FilterChain chain = (req, res) -> {
            invoked.set(true);
            principalSeen[0] = AuthServletFilter.principal((HttpServletRequest) req);
        };

        filter.doFilter(request, response, chain);

        assertTrue(invoked.get());
        assertEquals(200, response.getStatus());
        assertEquals(admin, principalSeen[0]);
        assertEquals(admin, AuthServletFilter.requirePrincipal(request));
    }

    @Test
    void authenticatesTokenFromQueryParameter() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/realtime/ws");
        request.setParameter("token", TOKEN_SERVICE.issue(admin));
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean invoked = new AtomicBoolean();
        FilterChain chain = (req, res) -> invoked.set(true);

        filter.doFilter(request, response, chain);

        assertTrue(invoked.get());
        assertEquals(admin, AuthServletFilter.principal(request));
    }

    @Test
    void rejectsInvalidToken() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/owners");
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer invalid.token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean invoked = new AtomicBoolean();
        FilterChain chain = (req, res) -> invoked.set(true);

        filter.doFilter(request, response, chain);

        assertFalse(invoked.get());
        assertEquals(401, response.getStatus());
    }

    @Test
    void rejectsDisallowedRole() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/vets");
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_SERVICE.issue(vet));
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean invoked = new AtomicBoolean();
        FilterChain chain = (req, res) -> invoked.set(true);

        filter.doFilter(request, response, chain);

        assertFalse(invoked.get());
        assertEquals(403, response.getStatus());
        assertTrue(response.getContentAsString().contains("\"error\":\"forbidden\""));
        assertEquals(vet, AuthServletFilter.principal(request));
    }

    @Test
    void allowsOptionsPreflightWithoutToken() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("OPTIONS", "/owners");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean invoked = new AtomicBoolean();
        FilterChain chain = (req, res) -> invoked.set(true);

        filter.doFilter(request, response, chain);

        assertTrue(invoked.get());
        assertEquals(200, response.getStatus());
    }

    @Test
    void requirePrincipalAndRequireAdminValidateRole() {
        MockHttpServletRequest anonymous = new MockHttpServletRequest();
        RequestAuthException unauthenticated = assertThrows(RequestAuthException.class,
            () -> AuthServletFilter.requirePrincipal(anonymous));
        assertEquals(HttpStatus.UNAUTHORIZED.value(), unauthenticated.getStatusCode().value());

        MockHttpServletRequest vetRequest = new MockHttpServletRequest();
        vetRequest.setAttribute(AuthDefaults.PRINCIPAL_ATTRIBUTE, vet);
        RequestAuthException forbidden = assertThrows(RequestAuthException.class,
            () -> AuthServletFilter.requireAdmin(vetRequest));
        assertEquals(HttpStatus.FORBIDDEN.value(), forbidden.getStatusCode().value());

        MockHttpServletRequest adminRequest = new MockHttpServletRequest();
        adminRequest.setAttribute(AuthDefaults.PRINCIPAL_ATTRIBUTE, admin);
        assertSame(admin, AuthServletFilter.requirePrincipal(adminRequest));
        AuthServletFilter.requireAdmin(adminRequest);
    }

    @Test
    void pathMatchesChecksMethodAndPath() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/vets");

        assertTrue(AuthServletFilter.pathMatches(request, "POST", "/vets"));
        assertTrue(AuthServletFilter.pathMatches(request, "post", "/vets"));
        assertFalse(AuthServletFilter.pathMatches(request, "GET", "/vets"));
        assertFalse(AuthServletFilter.pathMatches(request, "POST", "/owners"));
    }

    private static void assertNullPrincipal(HttpServletRequest request) {
        org.junit.jupiter.api.Assertions.assertNull(AuthServletFilter.principal(request));
    }

    private static final class TestFilter extends AuthServletFilter {

        private final BiPredicate<AuthPrincipal, HttpServletRequest> allowed;

        private TestFilter(TokenService tokenService, BiPredicate<AuthPrincipal, HttpServletRequest> allowed) {
            super(tokenService);
            this.allowed = allowed;
        }

        @Override
        protected boolean isPublic(HttpServletRequest request) {
            return pathMatches(request, "POST", "/auth/login");
        }

        @Override
        protected boolean isAllowed(AuthPrincipal principal, HttpServletRequest request) {
            return allowed.test(principal, request);
        }
    }
}

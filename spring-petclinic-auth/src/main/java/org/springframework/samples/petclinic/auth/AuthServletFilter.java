package org.springframework.samples.petclinic.auth;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Servlet filter that authenticates bearer tokens and delegates role-specific
 * authorization to subclasses.
 */
public abstract class AuthServletFilter extends OncePerRequestFilter {

    private static final String TOKEN_QUERY_PARAM = "token";

    private final TokenService tokenService;

    protected AuthServletFilter(TokenService tokenService) {
        this.tokenService = tokenService;
    }

    protected TokenService tokenService() {
        return tokenService;
    }

    /**
     * Paths that may be called without a token (for example login, health checks and docs).
     */
    protected abstract boolean isPublic(HttpServletRequest request);

    /**
     * Role/path authorization for authenticated requests.
     */
    protected boolean isAllowed(AuthPrincipal principal, HttpServletRequest request) {
        return true;
    }

    /**
     * Returns the authenticated principal for the current request, if any.
     */
    public static AuthPrincipal principal(HttpServletRequest request) {
        Object value = request.getAttribute(AuthDefaults.PRINCIPAL_ATTRIBUTE);
        return value instanceof AuthPrincipal principal ? principal : null;
    }

    public static AuthPrincipal requirePrincipal(HttpServletRequest request) {
        AuthPrincipal principal = principal(request);
        if (principal == null) {
            throw new RequestAuthException(HttpStatus.UNAUTHORIZED, "Authentication required.");
        }
        return principal;
    }

    public static void requireAdmin(HttpServletRequest request) {
        AuthPrincipal principal = requirePrincipal(request);
        if (!principal.isAdmin()) {
            throw new RequestAuthException(HttpStatus.FORBIDDEN, "Administrator role is required.");
        }
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
        throws ServletException, IOException {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = BearerTokens.fromHeader(request.getHeader(HttpHeaders.AUTHORIZATION));
        if (token == null) {
            token = request.getParameter(TOKEN_QUERY_PARAM);
        }
        Optional<AuthPrincipal> principal = token == null || token.isBlank()
            ? Optional.empty()
            : tokenService.verify(token);

        if (principal.isEmpty()) {
            if (isPublic(request)) {
                filterChain.doFilter(request, response);
                return;
            }
            writeError(response, HttpStatus.UNAUTHORIZED, "unauthorized", "Authentication required.");
            return;
        }

        request.setAttribute(AuthDefaults.PRINCIPAL_ATTRIBUTE, principal.get());
        if (isPublic(request) || isAllowed(principal.get(), request)) {
            filterChain.doFilter(request, response);
            return;
        }
        writeError(response, HttpStatus.FORBIDDEN, "forbidden", "You do not have permission to perform this action.");
    }

    private static void writeError(HttpServletResponse response, HttpStatus status, String code, String message)
        throws IOException {
        response.setStatus(status.value());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write("{\"error\":\"" + code + "\",\"message\":\"" + message + "\"}");
    }

    public static boolean pathMatches(HttpServletRequest request, String method, String path) {
        return method.equalsIgnoreCase(request.getMethod()) && path.equals(request.getRequestURI());
    }
}

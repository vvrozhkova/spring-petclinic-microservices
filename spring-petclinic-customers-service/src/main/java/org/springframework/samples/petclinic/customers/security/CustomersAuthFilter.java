package org.springframework.samples.petclinic.customers.security;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.HttpMethod;
import org.springframework.samples.petclinic.auth.AuthPrincipal;
import org.springframework.samples.petclinic.auth.AuthServletFilter;
import org.springframework.samples.petclinic.auth.TokenService;

public class CustomersAuthFilter extends AuthServletFilter {

    public CustomersAuthFilter(TokenService tokenService) {
        super(tokenService);
    }

    @Override
    protected boolean isPublic(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.startsWith("/actuator")
            || path.startsWith("/v3/api-docs")
            || path.startsWith("/swagger-ui")
            || path.startsWith("/scalar")
            || path.startsWith("/docs")
            || path.equals("/error");
    }

    @Override
    protected boolean isAllowed(AuthPrincipal principal, HttpServletRequest request) {
        String method = request.getMethod();
        if (HttpMethod.GET.matches(method) || HttpMethod.HEAD.matches(method)) {
            return true;
        }
        return principal.isAdmin();
    }
}

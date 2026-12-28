package org.springframework.samples.petclinic.visits.security;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.samples.petclinic.auth.AuthServletFilter;
import org.springframework.samples.petclinic.auth.TokenService;

public class VisitsAuthFilter extends AuthServletFilter {

    public VisitsAuthFilter(TokenService tokenService) {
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
}

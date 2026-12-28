package org.springframework.samples.petclinic.appointments.security;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.samples.petclinic.auth.AuthServletFilter;
import org.springframework.samples.petclinic.auth.TokenService;

public class AppointmentsAuthFilter extends AuthServletFilter {

    public AppointmentsAuthFilter(TokenService tokenService) {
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

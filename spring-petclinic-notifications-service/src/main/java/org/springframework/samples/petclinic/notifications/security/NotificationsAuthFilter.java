package org.springframework.samples.petclinic.notifications.security;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.samples.petclinic.auth.AuthServletFilter;
import org.springframework.samples.petclinic.auth.TokenService;

public class NotificationsAuthFilter extends AuthServletFilter {

    public NotificationsAuthFilter(TokenService tokenService) {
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

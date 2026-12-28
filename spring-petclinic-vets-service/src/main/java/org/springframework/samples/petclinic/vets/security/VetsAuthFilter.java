package org.springframework.samples.petclinic.vets.security;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.samples.petclinic.auth.AuthPrincipal;
import org.springframework.samples.petclinic.auth.AuthServletFilter;
import org.springframework.samples.petclinic.auth.TokenService;
import org.springframework.http.HttpMethod;

public class VetsAuthFilter extends AuthServletFilter {

    public VetsAuthFilter(TokenService tokenService) {
        super(tokenService);
    }

    @Override
    protected boolean isPublic(HttpServletRequest request) {
        String path = request.getRequestURI();
        if (path.startsWith("/actuator")
            || path.startsWith("/v3/api-docs")
            || path.startsWith("/swagger-ui")
            || path.startsWith("/scalar")
            || path.startsWith("/docs")
            || path.equals("/error")) {
            return true;
        }
        return path.equals("/auth/login") && HttpMethod.POST.matches(request.getMethod());
    }

    @Override
    protected boolean isAllowed(AuthPrincipal principal, HttpServletRequest request) {
        String method = request.getMethod();
        if (HttpMethod.GET.matches(method) || HttpMethod.HEAD.matches(method)) {
            return true;
        }
        if (request.getRequestURI().equals("/vets") && HttpMethod.POST.matches(method)) {
            return principal.isAdmin();
        }
        return principal.isAdmin();
    }
}

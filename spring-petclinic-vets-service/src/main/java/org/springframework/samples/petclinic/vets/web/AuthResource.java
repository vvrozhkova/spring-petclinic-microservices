package org.springframework.samples.petclinic.vets.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.samples.petclinic.auth.AuthPrincipal;
import org.springframework.samples.petclinic.auth.AuthServletFilter;
import org.springframework.samples.petclinic.vets.service.AuthService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
@Tag(name = "Аутентификация", description = "Вход ветеринаров и администраторов")
class AuthResource {

    private final AuthService authService;

    AuthResource(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    @Operation(summary = "Вход в систему", description = "Проверяет логин и пароль и возвращает bearer-токен.")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        AuthPrincipal principal = authService.authenticate(request.username(), request.password())
            .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                HttpStatus.UNAUTHORIZED, "Invalid username or password"));
        String token = authService.issueToken(principal);
        return ResponseEntity.ok(new LoginResponse(
            token,
            principal.username(),
            principal.role(),
            principal.vetId(),
            principal.firstName(),
            principal.lastName()));
    }

    @GetMapping("/me")
    @Operation(summary = "Текущий пользователь", description = "Возвращает данные пользователя из bearer-токена.")
    public CurrentUserResponse currentUser(HttpServletRequest request) {
        AuthPrincipal principal = AuthServletFilter.requirePrincipal(request);
        return new CurrentUserResponse(
            principal.username(),
            principal.role(),
            principal.vetId(),
            principal.firstName(),
            principal.lastName());
    }
}

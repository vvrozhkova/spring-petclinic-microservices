package org.springframework.samples.petclinic.vets.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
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
@Tag(name = "Аутентификация", description = "Вход ветеринаров и администраторов и данные текущего пользователя")
class AuthResource {

    private final AuthService authService;

    AuthResource(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    @SecurityRequirements
    @Operation(summary = "Вход в систему",
        description = "Публичный эндпоинт. Проверяет логин и пароль ветеринара или администратора (логин нечувствителен к регистру и пробелам по краям) "
            + "и возвращает bearer-токен, логин, роль (`ADMIN` или `VET`), `vetId` (для ветеринара; у администратора `null`), имя и фамилию. "
            + "Через API Gateway доступен как `POST /api/vet/auth/login` — единственный публичный `/api/**`-маршрут шлюза. "
            + "Токен подписан HMAC-SHA256 и действует `petclinic.auth.token-ttl-minutes` минут (по умолчанию 480); передавайте его в заголовке `Authorization: Bearer <token>`.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Аутентификация успешна, возвращён bearer-токен и данные пользователя",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = LoginResponse.class))),
        @ApiResponse(responseCode = "400", description = "Тело запроса отсутствует или содержит ошибки валидации"),
        @ApiResponse(responseCode = "401", description = "Неверный логин или пароль")
    })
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
    @Operation(summary = "Текущий пользователь",
        description = "Возвращает данные пользователя из bearer-токена: логин, роль (`ADMIN` или `VET`), `vetId` (для ветеринара), имя и фамилию. "
            + "Доступно любому аутентифицированному пользователю. Через API Gateway доступен как `GET /api/vet/auth/me`.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Данные текущего пользователя",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = CurrentUserResponse.class))),
        @ApiResponse(responseCode = "401", description = "Токен отсутствует, недействителен или просрочен")
    })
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

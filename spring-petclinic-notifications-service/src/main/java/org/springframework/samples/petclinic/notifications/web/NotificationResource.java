package org.springframework.samples.petclinic.notifications.web;

import io.micrometer.core.annotation.Timed;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.samples.petclinic.auth.AuthPrincipal;
import org.springframework.samples.petclinic.auth.AuthServletFilter;
import org.springframework.samples.petclinic.notifications.service.NotificationService;
import org.springframework.samples.petclinic.notifications.service.NotificationService.NotificationFeed;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/notifications")
@Timed("petclinic.notification")
@Tag(name = "Уведомления", description = "Просмотр ленты уведомлений и отметка уведомлений прочитанными. Все эндпоинты требуют bearer-токен; VET работает только со своим скоупом, ADMIN — с общей лентой")
class NotificationResource {

    private static final Logger log = LoggerFactory.getLogger(NotificationResource.class);

    private final NotificationService notificationService;

    NotificationResource(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    @Operation(summary = "Получить ленту уведомлений",
        description = "Возвращает последние уведомления (сначала новые, не более `petclinic.notifications.max-items`, по умолчанию 200) вместе с текущим количеством непрочитанных. "
            + "Скоуп определяется токеном: `VET` получает только уведомления своего скоупа (`notifications:vet:{vetId}:items`), `ADMIN` — общую ленту (`notifications:items`).")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Лента уведомлений возвращена",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = NotificationFeed.class))),
        @ApiResponse(responseCode = "401", description = "Токен отсутствует, недействителен или просрочен")
    })
    public NotificationFeed getNotifications(HttpServletRequest request) {
        AuthPrincipal principal = AuthServletFilter.requirePrincipal(request);
        log.info("[request from api-gateway to notifications-service] GET /notifications: listing notifications");
        NotificationFeed feed = notificationService.getNotifications(principal);
        log.info("[response from notifications-service to api-gateway] GET /notifications: notifications listed {}", feed);
        return feed;
    }

    @GetMapping("/unread-count")
    @Operation(summary = "Получить количество непрочитанных уведомлений",
        description = "Возвращает текущее количество непрочитанных уведомлений в скоупе пользователя из токена: `VET` — `notifications:vet:{vetId}:unread-count`, `ADMIN` — `notifications:unread-count`.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Количество непрочитанных возвращено",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = UnreadCountResponse.class))),
        @ApiResponse(responseCode = "401", description = "Токен отсутствует, недействителен или просрочен")
    })
    public UnreadCountResponse getUnreadCount(HttpServletRequest request) {
        AuthPrincipal principal = AuthServletFilter.requirePrincipal(request);
        log.info("[request from api-gateway to notifications-service] GET /notifications/unread-count: getting unread count");
        UnreadCountResponse response = new UnreadCountResponse(notificationService.getUnreadCount(principal));
        log.info("[response from notifications-service to api-gateway] GET /notifications/unread-count: unread count returned {}", response);
        return response;
    }

    @PostMapping("/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Отметить уведомление прочитанным",
        description = "Отмечает уведомление с указанным id прочитанным в скоупе пользователя из токена (`VET` — только своя лента, `ADMIN` — общая лента) и уменьшает счётчик непрочитанных, если оно было непрочитано. "
            + "Если id неизвестен или не принадлежит скоупу, операция ничего не делает; эндпоинт всегда возвращает 204 No Content.")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Уведомление отмечено прочитанным (или проигнорировано, если не найдено в скоупе)"),
        @ApiResponse(responseCode = "401", description = "Токен отсутствует, недействителен или просрочен")
    })
    public void markNotificationRead(
        @Parameter(description = "Идентификатор уведомления", example = "3f1c2a9e-7b8d-4f0a-9c1e-2d3b4a5c6d7e")
        @PathVariable String id,
        HttpServletRequest request) {
        AuthPrincipal principal = AuthServletFilter.requirePrincipal(request);
        log.info("[request from api-gateway to notifications-service] POST /notifications/{}/read: marking notification read", id);
        notificationService.markNotificationRead(id, principal);
        log.info("[response from notifications-service to api-gateway] POST /notifications/{}/read: notification marked read (204 No Content)", id);
    }

    @PostMapping("/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Отметить все уведомления прочитанными",
        description = "Отмечает все уведомления в скоупе пользователя из токена (`VET` — только свои, `ADMIN` — в общей ленте) прочитанными и сбрасывает счётчик непрочитанных в ноль.")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Все уведомления в скоупе отмечены прочитанными"),
        @ApiResponse(responseCode = "401", description = "Токен отсутствует, недействителен или просрочен")
    })
    public void markAllRead(HttpServletRequest request) {
        AuthPrincipal principal = AuthServletFilter.requirePrincipal(request);
        log.info("[request from api-gateway to notifications-service] POST /notifications/read: marking all notifications read");
        notificationService.markAllRead(principal);
        log.info("[response from notifications-service to api-gateway] POST /notifications/read: all notifications marked read (204 No Content)");
    }

    @Schema(description = "Количество непрочитанных уведомлений")
    public record UnreadCountResponse(
        @Schema(description = "Количество непрочитанных уведомлений", example = "5")
        long unreadCount) {
    }
}

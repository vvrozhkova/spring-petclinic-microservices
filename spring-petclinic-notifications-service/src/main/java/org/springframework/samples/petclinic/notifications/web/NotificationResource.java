package org.springframework.samples.petclinic.notifications.web;

import io.micrometer.core.annotation.Timed;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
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
@Tag(name = "Notifications", description = "Read the notification feed and mark notifications as read")
class NotificationResource {

    private static final Logger log = LoggerFactory.getLogger(NotificationResource.class);

    private final NotificationService notificationService;

    NotificationResource(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    @Operation(summary = "Get notification feed",
        description = "Returns the most recent notifications (newest first, limited by `petclinic.notifications.max-items`, default 200) together with the current unread count.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Notification feed returned",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = NotificationFeed.class)))
    })
    public NotificationFeed getNotifications() {
        log.info("[request from api-gateway to notifications-service] GET /notifications: listing notifications");
        NotificationFeed feed = notificationService.getNotifications();
        log.info("[response from notifications-service to api-gateway] GET /notifications: notifications listed {}", feed);
        return feed;
    }

    @GetMapping("/unread-count")
    @Operation(summary = "Get unread notification count",
        description = "Returns the current number of unread notifications.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Unread count returned",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = UnreadCountResponse.class)))
    })
    public UnreadCountResponse getUnreadCount() {
        log.info("[request from api-gateway to notifications-service] GET /notifications/unread-count: getting unread count");
        UnreadCountResponse response = new UnreadCountResponse(notificationService.getUnreadCount());
        log.info("[response from notifications-service to api-gateway] GET /notifications/unread-count: unread count returned {}", response);
        return response;
    }

    @PostMapping("/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Mark a notification as read",
        description = "Marks the notification with the given id as read and decrements the unread counter if it was unread. "
            + "If the id is unknown the operation is a no-op; the endpoint always returns 204 No Content.")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Notification marked as read (or ignored when unknown)")
    })
    public void markNotificationRead(
        @Parameter(description = "Notification identifier", example = "3f1c2a9e-7b8d-4f0a-9c1e-2d3b4a5c6d7e")
        @PathVariable String id) {
        log.info("[request from api-gateway to notifications-service] POST /notifications/{}/read: marking notification read", id);
        notificationService.markNotificationRead(id);
        log.info("[response from notifications-service to api-gateway] POST /notifications/{}/read: notification marked read (204 No Content)", id);
    }

    @PostMapping("/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Mark all notifications as read",
        description = "Marks every notification in the feed as read and resets the unread counter to zero.")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "All notifications marked as read")
    })
    public void markAllRead() {
        log.info("[request from api-gateway to notifications-service] POST /notifications/read: marking all notifications read");
        notificationService.markAllRead();
        log.info("[response from notifications-service to api-gateway] POST /notifications/read: all notifications marked read (204 No Content)");
    }

    @Schema(description = "Unread notification count")
    public record UnreadCountResponse(
        @Schema(description = "Number of unread notifications", example = "5")
        long unreadCount) {
    }
}

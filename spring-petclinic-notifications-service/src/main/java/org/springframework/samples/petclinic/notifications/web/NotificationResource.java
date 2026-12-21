package org.springframework.samples.petclinic.notifications.web;

import io.micrometer.core.annotation.Timed;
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
class NotificationResource {

    private static final Logger log = LoggerFactory.getLogger(NotificationResource.class);

    private final NotificationService notificationService;

    NotificationResource(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public NotificationFeed getNotifications() {
        log.info("[request from api-gateway to notifications-service] GET /notifications: listing notifications");
        NotificationFeed feed = notificationService.getNotifications();
        log.info("[response from notifications-service to api-gateway] GET /notifications: notifications listed {}", feed);
        return feed;
    }

    @GetMapping("/unread-count")
    public UnreadCountResponse getUnreadCount() {
        log.info("[request from api-gateway to notifications-service] GET /notifications/unread-count: getting unread count");
        UnreadCountResponse response = new UnreadCountResponse(notificationService.getUnreadCount());
        log.info("[response from notifications-service to api-gateway] GET /notifications/unread-count: unread count returned {}", response);
        return response;
    }

    @PostMapping("/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markNotificationRead(@PathVariable String id) {
        log.info("[request from api-gateway to notifications-service] POST /notifications/{}/read: marking notification read", id);
        notificationService.markNotificationRead(id);
        log.info("[response from notifications-service to api-gateway] POST /notifications/{}/read: notification marked read (204 No Content)", id);
    }

    @PostMapping("/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markAllRead() {
        log.info("[request from api-gateway to notifications-service] POST /notifications/read: marking all notifications read");
        notificationService.markAllRead();
        log.info("[response from notifications-service to api-gateway] POST /notifications/read: all notifications marked read (204 No Content)");
    }

    public record UnreadCountResponse(long unreadCount) {
    }
}

package org.springframework.samples.petclinic.notifications.web;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.samples.petclinic.auth.AuthDefaults;
import org.springframework.samples.petclinic.auth.AuthPrincipal;
import org.springframework.samples.petclinic.notifications.service.NotificationService;
import org.springframework.samples.petclinic.notifications.service.NotificationService.NotificationFeed;
import org.springframework.samples.petclinic.notifications.service.NotificationService.NotificationItem;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(NotificationResource.class)
@ActiveProfiles("test")
class NotificationResourceTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    NotificationService notificationService;

    @Test
    void shouldReturnNotificationsAndUnreadCount() throws Exception {
        NotificationItem item = new NotificationItem("n-1", "e-1", "APPOINTMENT_BOOKED",
            "Appointment booked", "Appointment #1 booked", "2026-12-15T10:00:00Z", Map.of("appointmentId", 1), false);
        given(notificationService.getNotifications(any(AuthPrincipal.class)))
            .willReturn(new NotificationFeed(List.of(item), 3));

        mvc.perform(withAdmin(get("/notifications")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].id").value("n-1"))
            .andExpect(jsonPath("$.items[0].type").value("APPOINTMENT_BOOKED"))
            .andExpect(jsonPath("$.items[0].read").value(false))
            .andExpect(jsonPath("$.unreadCount").value(3));
    }

    @Test
    void shouldReturnUnreadCount() throws Exception {
        given(notificationService.getUnreadCount(any(AuthPrincipal.class))).willReturn(5L);

        mvc.perform(withAdmin(get("/notifications/unread-count")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.unreadCount").value(5));
    }

    @Test
    void shouldMarkNotificationRead() throws Exception {
        mvc.perform(withAdmin(post("/notifications/n-1/read")))
            .andExpect(status().isNoContent());

        then(notificationService).should().markNotificationRead(eq("n-1"), any(AuthPrincipal.class));
    }

    @Test
    void shouldMarkAllRead() throws Exception {
        mvc.perform(withAdmin(post("/notifications/read")))
            .andExpect(status().isNoContent());

        then(notificationService).should().markAllRead(any(AuthPrincipal.class));
    }

    @Test
    void shouldRequireAuthentication() throws Exception {
        mvc.perform(get("/notifications"))
            .andExpect(status().isUnauthorized());
    }

    private static MockHttpServletRequestBuilder withAdmin(MockHttpServletRequestBuilder builder) {
        return builder.requestAttr(AuthDefaults.PRINCIPAL_ATTRIBUTE, AuthPrincipal.admin());
    }
}

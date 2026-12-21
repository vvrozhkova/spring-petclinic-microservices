package org.springframework.samples.petclinic.realtime.web;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.samples.petclinic.realtime.service.ScheduleSubscription;
import org.springframework.web.socket.WebSocketSession;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class ScheduleSubscriptionRegistryTest {

    ScheduleSubscriptionRegistry registry = new ScheduleSubscriptionRegistry();

    ScheduleSubscription subscription = new ScheduleSubscription(3, LocalDate.of(2026, 12, 21));

    @BeforeEach
    void registerSessions() {
        registry.register(session("s-1"));
        registry.register(session("s-2"));
    }

    @Test
    void shouldShareSubscriptionBetweenSessions() {
        assertTrue(registry.subscribe("s-1", subscription, 10));
        assertTrue(registry.subscribe("s-2", subscription, 10));

        List<WebSocketSession> subscribers = registry.subscribers(subscription);
        assertEquals(2, subscribers.size());
        assertEquals(2, registry.activeSessions());
        assertEquals(2, registry.activeSubscriptions());
    }

    @Test
    void shouldTreatDuplicateSubscribeAsIdempotent() {
        assertTrue(registry.subscribe("s-1", subscription, 1));
        assertTrue(registry.subscribe("s-1", subscription, 1));

        assertEquals(1, registry.subscriptionCount("s-1"));
        assertEquals(1, registry.activeSubscriptions());
    }

    @Test
    void shouldRejectSubscriptionAboveLimit() {
        assertTrue(registry.subscribe("s-1", subscription, 1));
        assertFalse(registry.subscribe("s-1", new ScheduleSubscription(4, LocalDate.of(2026, 12, 21)), 1));

        assertEquals(1, registry.subscriptionCount("s-1"));
        assertFalse(registry.isSubscribed("s-1", new ScheduleSubscription(4, LocalDate.of(2026, 12, 21))));
    }

    @Test
    void shouldRejectSubscribeForUnknownSession() {
        assertFalse(registry.subscribe("missing", subscription, 10));
        assertTrue(registry.subscribers(subscription).isEmpty());
    }

    @Test
    void shouldRemoveOnlyRequestedSubscription() {
        ScheduleSubscription other = new ScheduleSubscription(3, LocalDate.of(2026, 12, 22));
        registry.subscribe("s-1", subscription, 10);
        registry.subscribe("s-1", other, 10);

        registry.unsubscribe("s-1", subscription);

        assertFalse(registry.isSubscribed("s-1", subscription));
        assertTrue(registry.isSubscribed("s-1", other));
        assertTrue(registry.subscribers(subscription).isEmpty());
        assertEquals(1, registry.activeSubscriptions());
    }

    @Test
    void shouldCleanUpSubscriptionsWhenSessionUnregisters() {
        registry.subscribe("s-1", subscription, 10);
        registry.subscribe("s-2", subscription, 10);

        registry.unregister("s-1");

        assertEquals(1, registry.activeSessions());
        assertEquals(1, registry.activeSubscriptions());
        assertEquals(1, registry.subscribers(subscription).size());
    }

    private static WebSocketSession session(String id) {
        WebSocketSession session = mock(WebSocketSession.class);
        given(session.getId()).willReturn(id);
        return session;
    }
}

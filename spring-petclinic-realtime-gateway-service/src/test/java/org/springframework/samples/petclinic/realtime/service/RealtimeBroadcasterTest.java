package org.springframework.samples.petclinic.realtime.service;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.samples.petclinic.realtime.web.ScheduleSubscriptionRegistry;
import org.springframework.samples.petclinic.realtime.web.ServerMessages;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class RealtimeBroadcasterTest {

    ObjectMapper objectMapper = new ObjectMapper();

    SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();

    ScheduleSubscriptionRegistry subscriptions = new ScheduleSubscriptionRegistry();

    RealtimeMetrics metrics;

    RealtimeBroadcaster broadcaster;

    ScheduleChange change = new ScheduleChange("e-1", "AppointmentBooked", 3, "2026-12-21",
        12, "09:00", "2026-12-21T10:00:00Z");

    @BeforeEach
    void setUp() {
        metrics = new RealtimeMetrics(meterRegistry, subscriptions);
        broadcaster = new RealtimeBroadcaster(subscriptions, objectMapper, metrics);
    }

    @Test
    void shouldSendScheduleChangeOnlyToSubscribersOfMatchingVetAndDate() throws IOException {
        WebSocketSession matching = session("s-1");
        WebSocketSession otherDate = session("s-2");
        subscriptions.register(matching);
        subscriptions.register(otherDate);
        subscriptions.subscribe("s-1", new ScheduleSubscription(3, LocalDate.of(2026, 12, 21)), 10);
        subscriptions.subscribe("s-2", new ScheduleSubscription(3, LocalDate.of(2026, 12, 22)), 10);

        broadcaster.broadcast(change);

        ArgumentCaptor<TextMessage> message = ArgumentCaptor.forClass(TextMessage.class);
        verify(matching).sendMessage(message.capture());
        ServerMessages.ScheduleChanged sent = objectMapper.readValue(
            message.getValue().getPayload(), ServerMessages.ScheduleChanged.class);
        assertEquals("schedule-changed", sent.type());
        assertEquals("e-1", sent.eventId());
        assertEquals("AppointmentBooked", sent.eventType());
        assertEquals(3, sent.vetId());
        assertEquals("2026-12-21", sent.date());
        assertEquals(12, sent.appointmentId());
        assertEquals("09:00", sent.time());
        assertEquals("2026-12-21T10:00:00Z", sent.occurredAt());
        verify(otherDate, never()).sendMessage(any());
        assertEquals(1.0, meterRegistry.counter("petclinic.realtime.messages.delivered").count());
        assertEquals(2.0, meterRegistry.get("petclinic.realtime.sessions").gauge().value());
        assertEquals(2.0, meterRegistry.get("petclinic.realtime.subscriptions").gauge().value());
    }

    @Test
    void shouldSkipBroadcastWhenNobodySubscribed() throws IOException {
        broadcaster.broadcast(change);

        assertEquals(0.0, meterRegistry.counter("petclinic.realtime.messages.delivered").count());
        assertEquals(0.0, meterRegistry.counter("petclinic.realtime.errors").count());
    }

    @Test
    void shouldRemoveBrokenSessionAfterSendFailure() throws IOException {
        WebSocketSession broken = session("s-1");
        subscriptions.register(broken);
        subscriptions.subscribe("s-1", new ScheduleSubscription(3, LocalDate.of(2026, 12, 21)), 10);
        willThrow(new IOException("Connection closed")).given(broken).sendMessage(any());

        broadcaster.broadcast(change);

        assertEquals(0, subscriptions.subscriptionCount("s-1"));
        assertTrue(subscriptions.subscribers(new ScheduleSubscription(3, LocalDate.of(2026, 12, 21))).isEmpty());
        assertEquals(1.0, meterRegistry.counter("petclinic.realtime.errors").count());
        assertEquals(0.0, meterRegistry.counter("petclinic.realtime.messages.delivered").count());
    }

    @Test
    void shouldCountErrorForChangeWithInvalidDateWithoutThrowing() {
        ScheduleChange invalid = new ScheduleChange("e-2", "AppointmentBooked", 3, "bad-date",
            12, "09:00", "2026-12-21T10:00:00Z");

        broadcaster.broadcast(invalid);

        assertEquals(1.0, meterRegistry.counter("petclinic.realtime.errors").count());
    }

    private static WebSocketSession session(String id) {
        WebSocketSession session = mock(WebSocketSession.class);
        given(session.getId()).willReturn(id);
        return session;
    }
}

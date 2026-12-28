package org.springframework.samples.petclinic.realtime.web;

import java.io.IOException;
import java.net.URI;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.samples.petclinic.auth.AuthDefaults;
import org.springframework.samples.petclinic.auth.AuthPrincipal;
import org.springframework.samples.petclinic.realtime.config.RealtimeProperties;
import org.springframework.samples.petclinic.realtime.service.RealtimeMetrics;
import org.springframework.samples.petclinic.realtime.service.ScheduleSubscription;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class ScheduleWebSocketHandlerTest {

    ObjectMapper objectMapper = new ObjectMapper();

    SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();

    ScheduleSubscriptionRegistry registry = new ScheduleSubscriptionRegistry();

    RealtimeProperties properties = new RealtimeProperties("*", 2, "test-channel");

    RealtimeMetrics metrics;

    ScheduleWebSocketHandler handler;

    WebSocketSession session;

    @BeforeEach
    void setUp() {
        metrics = new RealtimeMetrics(meterRegistry, registry);
        handler = new ScheduleWebSocketHandler(objectMapper, registry, properties, metrics);
        session = mockSession("s-1");
        handler.afterConnectionEstablished(session);
    }

    @Test
    void shouldRegisterSessionOnConnection() {
        assertEquals(1, registry.activeSessions());
        assertEquals(1.0, meterRegistry.get("petclinic.realtime.sessions").gauge().value());
    }

    @Test
    void shouldReplyToPingWithPong() throws IOException {
        handler.handleTextMessage(session, new TextMessage("{\"type\":\"ping\"}"));

        ServerMessages.Pong pong = objectMapper.readValue(lastMessage().getPayload(), ServerMessages.Pong.class);
        assertEquals("pong", pong.type());
    }

    @Test
    void shouldSubscribeSessionAndConfirm() throws IOException {
        handler.handleTextMessage(session,
            new TextMessage("{\"type\":\"subscribe\",\"vetId\":3,\"date\":\"2026-12-21\"}"));

        assertTrue(registry.isSubscribed("s-1", new ScheduleSubscription(3, LocalDate.of(2026, 12, 21))));
        ServerMessages.Subscribed subscribed = objectMapper.readValue(
            lastMessage().getPayload(), ServerMessages.Subscribed.class);
        assertEquals("subscribed", subscribed.type());
        assertEquals(3, subscribed.vetId());
        assertEquals("2026-12-21", subscribed.date());
        assertEquals(1.0, meterRegistry.get("petclinic.realtime.subscriptions").gauge().value());
    }

    @Test
    void shouldKeepDuplicateSubscribeIdempotent() throws IOException {
        String command = "{\"type\":\"subscribe\",\"vetId\":3,\"date\":\"2026-12-21\"}";

        handler.handleTextMessage(session, new TextMessage(command));
        handler.handleTextMessage(session, new TextMessage(command));

        assertEquals(1, registry.subscriptionCount("s-1"));
        assertEquals(2, sentMessages().size());
    }

    @Test
    void shouldRejectSubscriptionAboveSessionLimit() throws IOException {
        handler.handleTextMessage(session,
            new TextMessage("{\"type\":\"subscribe\",\"vetId\":3,\"date\":\"2026-12-21\"}"));
        handler.handleTextMessage(session,
            new TextMessage("{\"type\":\"subscribe\",\"vetId\":3,\"date\":\"2026-12-22\"}"));
        handler.handleTextMessage(session,
            new TextMessage("{\"type\":\"subscribe\",\"vetId\":3,\"date\":\"2026-12-23\"}"));

        assertTrue(registry.isSubscribed("s-1", new ScheduleSubscription(3, LocalDate.of(2026, 12, 21))));
        assertTrue(registry.isSubscribed("s-1", new ScheduleSubscription(3, LocalDate.of(2026, 12, 22))));
        assertFalse(registry.isSubscribed("s-1", new ScheduleSubscription(3, LocalDate.of(2026, 12, 23))));
        assertEquals(2, registry.subscriptionCount("s-1"));
        ServerMessages.ErrorMessage error = objectMapper.readValue(
            lastMessage().getPayload(), ServerMessages.ErrorMessage.class);
        assertEquals("subscription_limit", error.code());
        assertEquals(1.0, meterRegistry.counter("petclinic.realtime.errors").count());
    }

    @Test
    void shouldRejectSubscribeWithInvalidDate() throws IOException {
        handler.handleTextMessage(session,
            new TextMessage("{\"type\":\"subscribe\",\"vetId\":3,\"date\":\"21-12-2026\"}"));

        assertEquals(0, registry.subscriptionCount("s-1"));
        ServerMessages.ErrorMessage error = objectMapper.readValue(
            lastMessage().getPayload(), ServerMessages.ErrorMessage.class);
        assertEquals("error", error.type());
        assertEquals("invalid_subscription", error.code());
    }

    @Test
    void shouldRejectSubscribeWithNonPositiveVetId() throws IOException {
        handler.handleTextMessage(session,
            new TextMessage("{\"type\":\"subscribe\",\"vetId\":0,\"date\":\"2026-12-21\"}"));

        assertEquals(0, registry.subscriptionCount("s-1"));
        ServerMessages.ErrorMessage error = objectMapper.readValue(
            lastMessage().getPayload(), ServerMessages.ErrorMessage.class);
        assertEquals("invalid_subscription", error.code());
    }

    @Test
    void shouldRemoveSubscriptionOnUnsubscribe() throws IOException {
        handler.handleTextMessage(session,
            new TextMessage("{\"type\":\"subscribe\",\"vetId\":3,\"date\":\"2026-12-21\"}"));
        handler.handleTextMessage(session,
            new TextMessage("{\"type\":\"unsubscribe\",\"vetId\":3,\"date\":\"2026-12-21\"}"));

        assertFalse(registry.isSubscribed("s-1", new ScheduleSubscription(3, LocalDate.of(2026, 12, 21))));
        assertEquals(0, registry.activeSubscriptions());
        List<TextMessage> messages = sentMessages();
        ServerMessages.Unsubscribed unsubscribed = objectMapper.readValue(
            messages.get(1).getPayload(), ServerMessages.Unsubscribed.class);
        assertEquals("unsubscribed", unsubscribed.type());
        assertEquals(3, unsubscribed.vetId());
    }

    @Test
    void shouldReportUnknownCommandType() throws IOException {
        handler.handleTextMessage(session, new TextMessage("{\"type\":\"dance\"}"));

        ServerMessages.ErrorMessage error = objectMapper.readValue(
            lastMessage().getPayload(), ServerMessages.ErrorMessage.class);
        assertEquals("unknown_type", error.code());
    }

    @Test
    void shouldReportMalformedJson() throws IOException {
        handler.handleTextMessage(session, new TextMessage("{not-json"));

        ServerMessages.ErrorMessage error = objectMapper.readValue(
            lastMessage().getPayload(), ServerMessages.ErrorMessage.class);
        assertEquals("invalid_message", error.code());
        assertEquals(1.0, meterRegistry.counter("petclinic.realtime.errors").count());
    }

    @Test
    void shouldCleanUpSessionAndSubscriptionsOnClose() throws IOException {
        handler.handleTextMessage(session,
            new TextMessage("{\"type\":\"subscribe\",\"vetId\":3,\"date\":\"2026-12-21\"}"));

        handler.afterConnectionClosed(session, CloseStatus.NORMAL);

        assertEquals(0, registry.activeSessions());
        assertEquals(0, registry.activeSubscriptions());
        assertEquals(0.0, meterRegistry.get("petclinic.realtime.sessions").gauge().value());
    }

    @Test
    void shouldCleanUpSessionOnTransportError() {
        handler.handleTransportError(session, new IOException("boom"));

        assertEquals(0, registry.activeSessions());
        assertEquals(1.0, meterRegistry.counter("petclinic.realtime.errors").count());
    }

    private TextMessage lastMessage() throws IOException {
        List<TextMessage> messages = sentMessages();
        return messages.get(messages.size() - 1);
    }

    private List<TextMessage> sentMessages() throws IOException {
        ArgumentCaptor<TextMessage> captor = ArgumentCaptor.forClass(TextMessage.class);
        verify(session, atLeastOnce()).sendMessage(captor.capture());
        return captor.getAllValues();
    }

    private static WebSocketSession mockSession(String id) {
        WebSocketSession session = mock(WebSocketSession.class);
        given(session.getId()).willReturn(id);
        given(session.getUri()).willReturn(URI.create("ws://localhost/ws"));
        java.util.Map<String, Object> attributes = new HashMap<>();
        attributes.put(AuthDefaults.PRINCIPAL_ATTRIBUTE, AuthPrincipal.admin());
        given(session.getAttributes()).willReturn(attributes);
        given(session.isOpen()).willReturn(true);
        return session;
    }
}

package org.springframework.samples.petclinic.realtime.web;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.samples.petclinic.auth.AuthDefaults;
import org.springframework.samples.petclinic.auth.AuthPrincipal;
import org.springframework.samples.petclinic.realtime.config.RealtimeProperties;
import org.springframework.samples.petclinic.realtime.service.RealtimeMetrics;
import org.springframework.samples.petclinic.realtime.service.ScheduleSubscription;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.ObjectMapper;

@Component
public class ScheduleWebSocketHandler extends TextWebSocketHandler {

    static final int SEND_TIME_LIMIT_MS = 5000;
    static final int BUFFER_SIZE_LIMIT_BYTES = 64 * 1024;

    private static final Logger LOG = LoggerFactory.getLogger(ScheduleWebSocketHandler.class);

    private final ObjectMapper objectMapper;
    private final ScheduleSubscriptionRegistry registry;
    private final RealtimeProperties properties;
    private final RealtimeMetrics metrics;

    ScheduleWebSocketHandler(
        ObjectMapper objectMapper,
        ScheduleSubscriptionRegistry registry,
        RealtimeProperties properties,
        RealtimeMetrics metrics) {
        this.objectMapper = objectMapper;
        this.registry = registry;
        this.properties = properties;
        this.metrics = metrics;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        if (principal(session) == null) {
            closeUnauthorized(session);
            return;
        }
        WebSocketSession concurrentSession = new ConcurrentWebSocketSessionDecorator(
            session, SEND_TIME_LIMIT_MS, BUFFER_SIZE_LIMIT_BYTES);
        registry.register(concurrentSession);
        LOG.info("[websocket] Client connected: sessionId={}, remoteAddress={}",
            session.getId(), session.getRemoteAddress());
    }

    private static AuthPrincipal principal(WebSocketSession session) {
        Object value = session.getAttributes().get(AuthDefaults.PRINCIPAL_ATTRIBUTE);
        return value instanceof AuthPrincipal principal ? principal : null;
    }

    private void closeUnauthorized(WebSocketSession session) {
        LOG.warn("[websocket] Rejecting unauthenticated session: sessionId={}", session.getId());
        try {
            session.close(CloseStatus.POLICY_VIOLATION.withReason("Authentication required"));
        } catch (IOException | RuntimeException ex) {
            LOG.debug("[websocket] Failed to close unauthenticated session {}: {}", session.getId(), ex.toString());
        }
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        String payload = message.getPayload();
        LOG.info("[request from client to realtime-gateway-service] [websocket] Received message: sessionId={}, message={}",
            session.getId(), payload);
        WebSocketSession target = registry.session(session.getId());
        if (target == null) {
            target = session;
        }
        if (principal(session) == null) {
            send(target, new ServerMessages.ErrorMessage("unauthorized", "Authentication is required."));
            return;
        }
        ClientCommand command;
        try {
            command = objectMapper.readValue(payload, ClientCommand.class);
        } catch (RuntimeException ex) {
            metrics.incrementErrors();
            LOG.warn("[response from realtime-gateway-service to client] [websocket] Invalid JSON message: sessionId={}, message={}, error={}",
                session.getId(), payload, ex.toString());
            send(target, new ServerMessages.ErrorMessage("invalid_message", "Message is not a valid JSON command."));
            return;
        }
        handleCommand(target, command);
    }

    private void handleCommand(WebSocketSession session, ClientCommand command) {
        if (command.type() == null) {
            send(session, new ServerMessages.ErrorMessage("invalid_message", "Message type is required."));
            return;
        }
        switch (command.type()) {
            case "ping" -> {
                LOG.info("[websocket] Heartbeat ping: sessionId={}", session.getId());
                send(session, new ServerMessages.Pong());
            }
            case "subscribe" -> handleSubscribe(session, command);
            case "unsubscribe" -> handleUnsubscribe(session, command);
            default -> {
                LOG.warn("[websocket] Unknown command type: sessionId={}, command={}", session.getId(), command);
                send(session, new ServerMessages.ErrorMessage("unknown_type", "Unknown message type: " + command.type()));
            }
        }
    }

    private void handleSubscribe(WebSocketSession session, ClientCommand command) {
        Optional<ScheduleSubscription> subscription = parseSubscription(command);
        if (subscription.isEmpty()) {
            LOG.warn("[websocket] Invalid subscribe command: sessionId={}, command={}", session.getId(), command);
            send(session, new ServerMessages.ErrorMessage(
                "invalid_subscription", "Subscribe requires a positive vetId and an ISO date (YYYY-MM-DD)."));
            return;
        }
        ScheduleSubscription parsed = subscription.get();
        boolean subscribed = registry.subscribe(
            session.getId(), parsed, properties.maxSubscriptionsPerSession());
        if (!subscribed) {
            metrics.incrementErrors();
            LOG.warn("[websocket] Subscription limit exceeded: sessionId={}, subscription={}, limit={}",
                session.getId(), parsed, properties.maxSubscriptionsPerSession());
            send(session, new ServerMessages.ErrorMessage(
                "subscription_limit", "Too many schedule subscriptions for this connection."));
            return;
        }
        LOG.info("[websocket] Subscription added: sessionId={}, subscription={}, sessionSubscriptions={}",
            session.getId(), parsed, registry.subscriptionCount(session.getId()));
        send(session, new ServerMessages.Subscribed(parsed.vetId(), parsed.date()));
    }

    private void handleUnsubscribe(WebSocketSession session, ClientCommand command) {
        Optional<ScheduleSubscription> subscription = parseSubscription(command);
        if (subscription.isEmpty()) {
            LOG.warn("[websocket] Invalid unsubscribe command: sessionId={}, command={}", session.getId(), command);
            send(session, new ServerMessages.ErrorMessage(
                "invalid_subscription", "Unsubscribe requires a positive vetId and an ISO date (YYYY-MM-DD)."));
            return;
        }
        ScheduleSubscription parsed = subscription.get();
        registry.unsubscribe(session.getId(), parsed);
        LOG.info("[websocket] Subscription removed: sessionId={}, subscription={}, sessionSubscriptions={}",
            session.getId(), parsed, registry.subscriptionCount(session.getId()));
        send(session, new ServerMessages.Unsubscribed(parsed.vetId(), parsed.date()));
    }

    private static Optional<ScheduleSubscription> parseSubscription(ClientCommand command) {
        if (command.vetId() == null || command.vetId() <= 0 || command.date() == null || command.date().isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(new ScheduleSubscription(command.vetId(), LocalDate.parse(command.date())));
        } catch (DateTimeParseException ex) {
            return Optional.empty();
        }
    }

    private void send(WebSocketSession session, Object message) {
        String payload = objectMapper.writeValueAsString(message);
        try {
            session.sendMessage(new TextMessage(payload));
            LOG.info("[response from realtime-gateway-service to client] [websocket] Sent message: sessionId={}, message={}",
                session.getId(), payload);
        } catch (IOException | RuntimeException ex) {
            metrics.incrementErrors();
            LOG.warn("[response from realtime-gateway-service to client] [websocket] Failed to send message: sessionId={}, message={}, error={}",
                session.getId(), payload, ex.toString());
        }
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        metrics.incrementErrors();
        LOG.error("[websocket] Transport error: sessionId={}, error={}",
            session.getId(), exception.toString(), exception);
        registry.unregister(session.getId());
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        registry.unregister(session.getId());
        LOG.info("[websocket] Client disconnected: sessionId={}, closeStatus={}", session.getId(), status);
    }
}

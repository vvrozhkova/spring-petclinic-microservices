package org.springframework.samples.petclinic.realtime.service;

import java.io.IOException;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.samples.petclinic.realtime.web.ScheduleSubscriptionRegistry;
import org.springframework.samples.petclinic.realtime.web.ServerMessages;
import org.springframework.stereotype.Service;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.ObjectMapper;

@Service
public class RealtimeBroadcaster {

    private static final Logger LOG = LoggerFactory.getLogger(RealtimeBroadcaster.class);

    private final ScheduleSubscriptionRegistry registry;
    private final ObjectMapper objectMapper;
    private final RealtimeMetrics metrics;

    public RealtimeBroadcaster(ScheduleSubscriptionRegistry registry, ObjectMapper objectMapper, RealtimeMetrics metrics) {
        this.registry = registry;
        this.objectMapper = objectMapper;
        this.metrics = metrics;
    }

    public void broadcast(ScheduleChange change) {
        ScheduleSubscription subscription;
        try {
            subscription = change.subscription();
        } catch (RuntimeException ex) {
            metrics.incrementErrors();
            LOG.warn("[websocket] Cannot resolve schedule subscription for change {}: {}", change, ex.toString());
            return;
        }
        List<WebSocketSession> subscribers = registry.subscribers(subscription);
        if (subscribers.isEmpty()) {
            LOG.info("[websocket] No subscribers for schedule {}: skipping event {}",
                subscription, change);
            return;
        }
        String payload = objectMapper.writeValueAsString(ServerMessages.ScheduleChanged.from(change));
        int delivered = 0;
        for (WebSocketSession session : subscribers) {
            try {
                session.sendMessage(new TextMessage(payload));
                delivered++;
                metrics.incrementMessagesDelivered();
                LOG.info("[response from realtime-gateway-service to client] [websocket] Sent schedule change: sessionId={}, message={}",
                    session.getId(), payload);
            } catch (IOException | RuntimeException ex) {
                metrics.incrementErrors();
                LOG.warn("[response from realtime-gateway-service to client] [websocket] Failed to send schedule change: sessionId={}, message={}, error={}",
                    session.getId(), payload, ex.toString());
                registry.unregister(session.getId());
                closeQuietly(session);
            }
        }
        LOG.info("[websocket] Broadcast {} for {}: delivered to {}/{} subscribers",
            change.eventType(), subscription, delivered, subscribers.size());
    }

    private static void closeQuietly(WebSocketSession session) {
        try {
            if (session.isOpen()) {
                session.close(CloseStatus.SERVER_ERROR);
            }
        } catch (IOException | RuntimeException ex) {
            LOG.debug("[websocket] Failed to close session {}: {}", session.getId(), ex.toString());
        }
    }
}

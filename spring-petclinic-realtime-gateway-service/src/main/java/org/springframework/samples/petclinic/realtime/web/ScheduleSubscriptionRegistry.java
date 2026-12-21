package org.springframework.samples.petclinic.realtime.web;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.samples.petclinic.realtime.service.ScheduleSubscription;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketSession;

@Component
public class ScheduleSubscriptionRegistry {

    private final Map<String, WebSocketSession> sessions = new HashMap<>();
    private final Map<String, Set<ScheduleSubscription>> subscriptionsBySession = new HashMap<>();
    private final Map<ScheduleSubscription, Set<String>> sessionsBySubscription = new HashMap<>();

    public synchronized void register(WebSocketSession session) {
        sessions.put(session.getId(), session);
        subscriptionsBySession.putIfAbsent(session.getId(), new HashSet<>());
    }

    public synchronized WebSocketSession session(String sessionId) {
        return sessions.get(sessionId);
    }

    public synchronized boolean subscribe(String sessionId, ScheduleSubscription subscription, int maxSubscriptionsPerSession) {
        if (!sessions.containsKey(sessionId)) {
            return false;
        }
        Set<ScheduleSubscription> subscriptions = subscriptionsBySession.computeIfAbsent(sessionId, id -> new HashSet<>());
        if (subscriptions.contains(subscription)) {
            return true;
        }
        if (subscriptions.size() >= maxSubscriptionsPerSession) {
            return false;
        }
        subscriptions.add(subscription);
        sessionsBySubscription.computeIfAbsent(subscription, key -> new HashSet<>()).add(sessionId);
        return true;
    }

    public synchronized void unsubscribe(String sessionId, ScheduleSubscription subscription) {
        Set<ScheduleSubscription> subscriptions = subscriptionsBySession.get(sessionId);
        if (subscriptions != null) {
            subscriptions.remove(subscription);
        }
        Set<String> sessionIds = sessionsBySubscription.get(subscription);
        if (sessionIds != null) {
            sessionIds.remove(sessionId);
            if (sessionIds.isEmpty()) {
                sessionsBySubscription.remove(subscription);
            }
        }
    }

    public synchronized void unregister(String sessionId) {
        sessions.remove(sessionId);
        Set<ScheduleSubscription> subscriptions = subscriptionsBySession.remove(sessionId);
        if (subscriptions == null) {
            return;
        }
        for (ScheduleSubscription subscription : subscriptions) {
            Set<String> sessionIds = sessionsBySubscription.get(subscription);
            if (sessionIds != null) {
                sessionIds.remove(sessionId);
                if (sessionIds.isEmpty()) {
                    sessionsBySubscription.remove(subscription);
                }
            }
        }
    }

    public synchronized boolean isSubscribed(String sessionId, ScheduleSubscription subscription) {
        Set<ScheduleSubscription> subscriptions = subscriptionsBySession.get(sessionId);
        return subscriptions != null && subscriptions.contains(subscription);
    }

    public synchronized List<WebSocketSession> subscribers(ScheduleSubscription subscription) {
        Set<String> sessionIds = sessionsBySubscription.get(subscription);
        if (sessionIds == null || sessionIds.isEmpty()) {
            return List.of();
        }
        List<WebSocketSession> result = new ArrayList<>(sessionIds.size());
        for (String sessionId : sessionIds) {
            WebSocketSession session = sessions.get(sessionId);
            if (session != null) {
                result.add(session);
            }
        }
        return result;
    }

    public synchronized int subscriptionCount(String sessionId) {
        Set<ScheduleSubscription> subscriptions = subscriptionsBySession.get(sessionId);
        return subscriptions == null ? 0 : subscriptions.size();
    }

    public synchronized int activeSessions() {
        return sessions.size();
    }

    public synchronized int activeSubscriptions() {
        int count = 0;
        for (Set<ScheduleSubscription> subscriptions : subscriptionsBySession.values()) {
            count += subscriptions.size();
        }
        return count;
    }
}

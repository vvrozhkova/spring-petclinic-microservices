package org.springframework.samples.petclinic.realtime.service;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.samples.petclinic.realtime.web.ScheduleSubscriptionRegistry;
import org.springframework.stereotype.Component;

@Component
public class RealtimeMetrics {

    private final Counter eventsConsumed;
    private final Counter eventsIgnored;
    private final Counter messagesDelivered;
    private final Counter errors;

    public RealtimeMetrics(MeterRegistry meterRegistry, ScheduleSubscriptionRegistry subscriptions) {
        this.eventsConsumed = Counter.builder("petclinic.realtime.events.consumed")
            .description("Appointment events published to Redis for broadcast")
            .register(meterRegistry);
        this.eventsIgnored = Counter.builder("petclinic.realtime.events.ignored")
            .description("Kafka records ignored because they do not change a schedule")
            .register(meterRegistry);
        this.messagesDelivered = Counter.builder("petclinic.realtime.messages.delivered")
            .description("Schedule change messages sent to WebSocket clients")
            .register(meterRegistry);
        this.errors = Counter.builder("petclinic.realtime.errors")
            .description("Errors while handling WebSocket, Kafka or Redis messages")
            .register(meterRegistry);
        Gauge.builder("petclinic.realtime.sessions", subscriptions, registry -> registry.activeSessions())
            .description("Active WebSocket sessions")
            .register(meterRegistry);
        Gauge.builder("petclinic.realtime.subscriptions", subscriptions, registry -> registry.activeSubscriptions())
            .description("Active schedule subscriptions")
            .register(meterRegistry);
    }

    public void incrementEventsConsumed() {
        eventsConsumed.increment();
    }

    public void incrementEventsIgnored() {
        eventsIgnored.increment();
    }

    public void incrementMessagesDelivered() {
        messagesDelivered.increment();
    }

    public void incrementErrors() {
        errors.increment();
    }
}

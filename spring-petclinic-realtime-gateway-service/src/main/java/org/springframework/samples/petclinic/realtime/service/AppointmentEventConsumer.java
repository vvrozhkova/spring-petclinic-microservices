package org.springframework.samples.petclinic.realtime.service;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.Set;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.samples.petclinic.realtime.config.EventTopics;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class AppointmentEventConsumer {

    static final Set<String> SCHEDULE_EVENT_TYPES = Set.of("AppointmentBooked", "AppointmentCancelled");

    private static final Logger LOG = LoggerFactory.getLogger(AppointmentEventConsumer.class);

    private final ObjectMapper objectMapper;
    private final RealtimeEventPublisher publisher;
    private final RealtimeMetrics metrics;

    AppointmentEventConsumer(ObjectMapper objectMapper, RealtimeEventPublisher publisher, RealtimeMetrics metrics) {
        this.objectMapper = objectMapper;
        this.publisher = publisher;
        this.metrics = metrics;
    }

    @KafkaListener(
        topics = EventTopics.APPOINTMENTS,
        groupId = "${spring.kafka.consumer.group-id:petclinic-realtime-gateway}")
    public void onEvent(ConsumerRecord<String, String> record) {
        LOG.info("[request from appointments-service to realtime-gateway-service] [kafka:{}] Received event: {}",
            record.topic(), record.value());
        ScheduleChange change = parse(record.value());
        if (change == null) {
            metrics.incrementEventsIgnored();
            LOG.info("[response from realtime-gateway-service to appointments-service] [kafka:{}] Event does not change a schedule, ignored: {}",
                record.topic(), record.value());
            return;
        }
        try {
            publisher.publish(change);
            metrics.incrementEventsConsumed();
            LOG.info("[response from realtime-gateway-service to appointments-service] [kafka:{}] Schedule change queued for broadcast: {}",
                record.topic(), change);
        } catch (RuntimeException ex) {
            metrics.incrementErrors();
            LOG.error("[response from realtime-gateway-service to appointments-service] [kafka:{}] Failed to publish schedule change: {}, error: {}",
                record.topic(), change, ex.toString(), ex);
            throw ex;
        }
    }

    ScheduleChange parse(String payload) {
        if (payload == null || payload.isBlank()) {
            LOG.warn("[kafka:{}] Empty event payload", EventTopics.APPOINTMENTS);
            return null;
        }
        EventEnvelope envelope;
        try {
            envelope = objectMapper.readValue(payload, EventEnvelope.class);
        } catch (RuntimeException ex) {
            LOG.warn("[kafka:{}] Malformed event payload: {}, error: {}",
                EventTopics.APPOINTMENTS, payload, ex.toString());
            return null;
        }
        if (envelope.eventId() == null || envelope.eventType() == null || envelope.data() == null) {
            LOG.warn("[kafka:{}] Event payload is missing required envelope fields: {}",
                EventTopics.APPOINTMENTS, payload);
            return null;
        }
        if (!SCHEDULE_EVENT_TYPES.contains(envelope.eventType())) {
            LOG.info("[kafka:{}] Event type {} does not affect a schedule (eventId={})",
                EventTopics.APPOINTMENTS, envelope.eventType(), envelope.eventId());
            return null;
        }
        Map<String, Object> data = envelope.data();
        Integer vetId = intValue(data.get("vetId"));
        Integer appointmentId = intValue(data.get("appointmentId"));
        String date = stringValue(data.get("date"));
        String time = stringValue(data.get("time"));
        if (vetId == null || appointmentId == null || date == null || time == null) {
            LOG.warn("[kafka:{}] Event {} is missing schedule fields: {}",
                EventTopics.APPOINTMENTS, envelope.eventId(), payload);
            return null;
        }
        try {
            LocalDate.parse(date);
        } catch (DateTimeParseException ex) {
            LOG.warn("[kafka:{}] Event {} has an invalid date: {}",
                EventTopics.APPOINTMENTS, envelope.eventId(), payload);
            return null;
        }
        return new ScheduleChange(
            envelope.eventId(), envelope.eventType(), vetId, date, appointmentId, time, envelope.occurredAt());
    }

    private static Integer intValue(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof String text && !text.isBlank()) {
            try {
                return Integer.valueOf(text.trim());
            } catch (NumberFormatException ex) {
                return null;
            }
        }
        return null;
    }

    private static String stringValue(Object value) {
        if (value == null) {
            return null;
        }
        String text = value.toString().trim();
        return text.isEmpty() ? null : text;
    }
}

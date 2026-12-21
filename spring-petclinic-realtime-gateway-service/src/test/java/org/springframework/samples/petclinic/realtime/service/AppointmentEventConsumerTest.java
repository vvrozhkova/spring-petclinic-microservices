package org.springframework.samples.petclinic.realtime.service;

import java.util.LinkedHashMap;
import java.util.Map;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.samples.petclinic.realtime.config.EventTopics;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class AppointmentEventConsumerTest {

    @Mock
    RealtimeEventPublisher publisher;

    @Mock
    RealtimeMetrics metrics;

    ObjectMapper objectMapper = new ObjectMapper();

    AppointmentEventConsumer consumer;

    @BeforeEach
    void setUp() {
        consumer = new AppointmentEventConsumer(objectMapper, publisher, metrics);
    }

    @Test
    void shouldPublishScheduleChangeForBookedAppointment() {
        String payload = envelope("AppointmentBooked", Map.of(
            "appointmentId", 12,
            "vetId", 3,
            "date", "2026-12-21",
            "time", "09:00"));

        consumer.onEvent(record(payload));

        ArgumentCaptor<ScheduleChange> captor = ArgumentCaptor.forClass(ScheduleChange.class);
        verify(publisher).publish(captor.capture());
        assertEquals(new ScheduleChange("e-1", "AppointmentBooked", 3, "2026-12-21", 12, "09:00", "2026-12-21T10:00:00Z"),
            captor.getValue());
        verify(metrics).incrementEventsConsumed();
        verify(metrics, never()).incrementEventsIgnored();
    }

    @Test
    void shouldPublishScheduleChangeForCancelledAppointmentWithStringNumbers() {
        String payload = envelope("AppointmentCancelled", Map.of(
            "appointmentId", "15",
            "vetId", "4",
            "date", "2026-12-22",
            "time", "11:30"));

        consumer.onEvent(record(payload));

        ArgumentCaptor<ScheduleChange> captor = ArgumentCaptor.forClass(ScheduleChange.class);
        verify(publisher).publish(captor.capture());
        assertEquals(4, captor.getValue().vetId());
        assertEquals(15, captor.getValue().appointmentId());
        assertEquals("AppointmentCancelled", captor.getValue().eventType());
    }

    @Test
    void shouldIgnoreEventTypeThatDoesNotAffectSchedule() {
        String payload = envelope("AppointmentReminder", Map.of(
            "appointmentId", 12,
            "vetId", 3,
            "date", "2026-12-21",
            "time", "09:00"));

        consumer.onEvent(record(payload));

        verifyNoInteractions(publisher);
        verify(metrics).incrementEventsIgnored();
        verify(metrics, never()).incrementEventsConsumed();
    }

    @Test
    void shouldIgnoreMalformedJson() {
        consumer.onEvent(record("{not-json"));

        verifyNoInteractions(publisher);
        verify(metrics).incrementEventsIgnored();
    }

    @Test
    void shouldIgnoreBlankPayload() {
        consumer.onEvent(record("   "));

        verifyNoInteractions(publisher);
        verify(metrics).incrementEventsIgnored();
    }

    @Test
    void shouldIgnoreEventMissingRequiredFields() {
        String payload = envelope("AppointmentBooked", Map.of(
            "appointmentId", 12,
            "vetId", 3,
            "date", "2026-12-21"));

        consumer.onEvent(record(payload));

        verifyNoInteractions(publisher);
        verify(metrics).incrementEventsIgnored();
    }

    @Test
    void shouldIgnoreEventWithInvalidDate() {
        String payload = envelope("AppointmentBooked", Map.of(
            "appointmentId", 12,
            "vetId", 3,
            "date", "21-12-2026",
            "time", "09:00"));

        consumer.onEvent(record(payload));

        verifyNoInteractions(publisher);
        verify(metrics).incrementEventsIgnored();
    }

    @Test
    void shouldRethrowWhenPublishingFailsSoKafkaRetries() {
        String payload = envelope("AppointmentBooked", Map.of(
            "appointmentId", 12,
            "vetId", 3,
            "date", "2026-12-21",
            "time", "09:00"));
        willThrow(new IllegalStateException("Redis is unavailable")).given(publisher).publish(any());

        assertThrows(IllegalStateException.class, () -> consumer.onEvent(record(payload)));

        verify(metrics).incrementErrors();
        verify(metrics, never()).incrementEventsConsumed();
    }

    private ConsumerRecord<String, String> record(String payload) {
        return new ConsumerRecord<>(EventTopics.APPOINTMENTS, 0, 0L, "12", payload);
    }

    private String envelope(String eventType, Map<String, Object> data) {
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("eventId", "e-1");
        envelope.put("eventType", eventType);
        envelope.put("occurredAt", "2026-12-21T10:00:00Z");
        envelope.put("aggregateType", "Appointment");
        envelope.put("aggregateId", "12");
        envelope.put("data", data);
        return objectMapper.writeValueAsString(envelope);
    }
}

package org.springframework.samples.petclinic.realtime.service;

import java.nio.charset.StandardCharsets;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.data.redis.connection.Message;
import org.springframework.samples.petclinic.realtime.config.RealtimeProperties;
import org.springframework.samples.petclinic.realtime.web.ScheduleSubscriptionRegistry;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class RealtimeMessageListenerTest {

    @Mock
    RealtimeBroadcaster broadcaster;

    @Mock
    Message message;

    ObjectMapper objectMapper = new ObjectMapper();

    SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();

    RealtimeMetrics metrics;

    RealtimeMessageListener listener;

    @BeforeEach
    void setUp() {
        metrics = new RealtimeMetrics(meterRegistry, new ScheduleSubscriptionRegistry());
        listener = new RealtimeMessageListener(
            objectMapper, broadcaster, new RealtimeProperties("*", 10, "test-channel"), metrics);
    }

    @Test
    void shouldParseRedisMessageAndBroadcastScheduleChange() {
        ScheduleChange change = new ScheduleChange("e-1", "AppointmentCancelled", 3, "2026-12-21",
            12, "09:00", "2026-12-21T10:00:00Z");
        given(message.getBody()).willReturn(objectMapper.writeValueAsString(change).getBytes(StandardCharsets.UTF_8));

        listener.onMessage(message, null);

        ArgumentCaptor<ScheduleChange> captor = ArgumentCaptor.forClass(ScheduleChange.class);
        verify(broadcaster).broadcast(captor.capture());
        assertEquals(change, captor.getValue());
        assertEquals(0.0, meterRegistry.counter("petclinic.realtime.errors").count());
    }

    @Test
    void shouldLogAndCountErrorForMalformedRedisMessage() {
        given(message.getBody()).willReturn("{not-json".getBytes(StandardCharsets.UTF_8));

        listener.onMessage(message, null);

        verifyNoInteractions(broadcaster);
        assertEquals(1.0, meterRegistry.counter("petclinic.realtime.errors").count());
    }
}

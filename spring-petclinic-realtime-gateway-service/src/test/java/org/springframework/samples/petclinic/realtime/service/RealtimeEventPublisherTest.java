package org.springframework.samples.petclinic.realtime.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.samples.petclinic.realtime.config.RealtimeProperties;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class RealtimeEventPublisherTest {

    @Mock
    StringRedisTemplate redis;

    ObjectMapper objectMapper = new ObjectMapper();

    RealtimeEventPublisher publisher;

    @BeforeEach
    void setUp() {
        publisher = new RealtimeEventPublisher(redis, objectMapper, new RealtimeProperties("*", 10, "test-channel"));
    }

    @Test
    void shouldSerializeAndPublishScheduleChangeToConfiguredChannel() {
        ScheduleChange change = new ScheduleChange("e-1", "AppointmentBooked", 3, "2026-12-21",
            12, "09:00", "2026-12-21T10:00:00Z");

        publisher.publish(change);

        ArgumentCaptor<String> payload = ArgumentCaptor.forClass(String.class);
        verify(redis).convertAndSend(eq("test-channel"), payload.capture());
        assertEquals(change, objectMapper.readValue(payload.getValue(), ScheduleChange.class));
    }
}

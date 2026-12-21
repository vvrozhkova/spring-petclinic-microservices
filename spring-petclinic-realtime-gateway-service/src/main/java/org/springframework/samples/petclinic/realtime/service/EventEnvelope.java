package org.springframework.samples.petclinic.realtime.service;

import java.util.Map;

public record EventEnvelope(
    String eventId,
    String eventType,
    String occurredAt,
    String aggregateType,
    String aggregateId,
    Map<String, Object> data) {
}

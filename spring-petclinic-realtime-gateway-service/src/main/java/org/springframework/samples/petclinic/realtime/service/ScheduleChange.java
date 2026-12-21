package org.springframework.samples.petclinic.realtime.service;

import org.springframework.core.style.ToStringCreator;

public record ScheduleChange(
    String eventId,
    String eventType,
    int vetId,
    String date,
    int appointmentId,
    String time,
    String occurredAt) {

    public ScheduleSubscription subscription() {
        return new ScheduleSubscription(vetId, java.time.LocalDate.parse(date));
    }

    @Override
    public String toString() {
        return new ToStringCreator(this)
            .append("eventId", eventId)
            .append("eventType", eventType)
            .append("vetId", vetId)
            .append("date", date)
            .append("appointmentId", appointmentId)
            .append("time", time)
            .append("occurredAt", occurredAt)
            .toString();
    }
}

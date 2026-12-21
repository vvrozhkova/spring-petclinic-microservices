package org.springframework.samples.petclinic.realtime.web;

import java.time.LocalDate;

import org.springframework.samples.petclinic.realtime.service.ScheduleChange;

public final class ServerMessages {

    private ServerMessages() {
    }

    public record Subscribed(String type, int vetId, String date) {
        public Subscribed(int vetId, LocalDate date) {
            this("subscribed", vetId, date.toString());
        }
    }

    public record Unsubscribed(String type, int vetId, String date) {
        public Unsubscribed(int vetId, LocalDate date) {
            this("unsubscribed", vetId, date.toString());
        }
    }

    public record Pong(String type) {
        public Pong() {
            this("pong");
        }
    }

    public record ErrorMessage(String type, String code, String message) {
        public ErrorMessage(String code, String message) {
            this("error", code, message);
        }
    }

    public record ScheduleChanged(
        String type,
        String eventId,
        String eventType,
        int vetId,
        String date,
        int appointmentId,
        String time,
        String occurredAt) {

        public static ScheduleChanged from(ScheduleChange change) {
            return new ScheduleChanged(
                "schedule-changed",
                change.eventId(),
                change.eventType(),
                change.vetId(),
                change.date(),
                change.appointmentId(),
                change.time(),
                change.occurredAt());
        }
    }
}

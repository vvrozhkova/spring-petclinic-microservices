package org.springframework.samples.petclinic.realtime.service;

import java.time.LocalDate;

import org.springframework.core.style.ToStringCreator;

public record ScheduleSubscription(int vetId, LocalDate date) {

    public String key() {
        return vetId + ":" + date;
    }

    @Override
    public String toString() {
        return new ToStringCreator(this)
            .append("vetId", vetId)
            .append("date", date)
            .toString();
    }
}

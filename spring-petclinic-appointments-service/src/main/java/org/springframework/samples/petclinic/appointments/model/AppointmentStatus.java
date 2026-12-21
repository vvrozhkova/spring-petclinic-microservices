package org.springframework.samples.petclinic.appointments.model;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Статус записи")
public enum AppointmentStatus {
    BOOKED,
    CANCELLED
}

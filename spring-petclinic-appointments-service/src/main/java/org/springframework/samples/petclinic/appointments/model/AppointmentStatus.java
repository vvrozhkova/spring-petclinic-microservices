package org.springframework.samples.petclinic.appointments.model;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Appointment status")
public enum AppointmentStatus {
    BOOKED,
    CANCELLED
}

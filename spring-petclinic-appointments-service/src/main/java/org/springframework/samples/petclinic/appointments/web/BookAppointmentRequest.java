package org.springframework.samples.petclinic.appointments.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record BookAppointmentRequest(
    @NotBlank String holdId,
    @Size(max = 500) String description) {
}

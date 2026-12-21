package org.springframework.samples.petclinic.appointments.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Request to confirm a slot hold and book the appointment")
public record BookAppointmentRequest(
    @Schema(description = "Hold identifier returned by POST /appointments/holds", example = "3f1c2a9e-7b8d-4f0a-9c1e-2d3b4a5c6d7e")
    @NotBlank String holdId,
    @Schema(description = "Optional appointment description (max 500 characters)", example = "Annual vaccination")
    @Size(max = 500) String description) {
}

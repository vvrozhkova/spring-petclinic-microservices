package org.springframework.samples.petclinic.appointments.web;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.time.LocalDate;

@Schema(description = "Temporary reservation of an appointment slot")
public record HoldResponse(
    @Schema(description = "Hold identifier to confirm via POST /appointments", example = "3f1c2a9e-7b8d-4f0a-9c1e-2d3b4a5c6d7e")
    String holdId,
    @Schema(description = "Vet identifier", example = "1")
    int vetId,
    @Schema(description = "Owner identifier", example = "1")
    int ownerId,
    @Schema(description = "Pet identifier", example = "1")
    int petId,
    @Schema(description = "Appointment date in yyyy-MM-dd format", example = "2026-12-21")
    LocalDate date,
    @Schema(description = "Appointment time in HH:mm format", example = "10:30")
    String time,
    @Schema(description = "Instant when the hold expires (ISO-8601 UTC)", example = "2026-12-21T09:20:00Z")
    Instant expiresAt) {
}

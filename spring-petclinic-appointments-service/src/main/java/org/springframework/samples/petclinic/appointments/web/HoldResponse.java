package org.springframework.samples.petclinic.appointments.web;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.time.LocalDate;

@Schema(description = "Временная бронь слота записи")
public record HoldResponse(
    @Schema(description = "Идентификатор брони для подтверждения через POST /appointments", example = "3f1c2a9e-7b8d-4f0a-9c1e-2d3b4a5c6d7e")
    String holdId,
    @Schema(description = "Идентификатор ветеринара", example = "1")
    int vetId,
    @Schema(description = "Идентификатор владельца", example = "1")
    int ownerId,
    @Schema(description = "Идентификатор питомца", example = "1")
    int petId,
    @Schema(description = "Дата записи в формате yyyy-MM-dd", example = "2026-12-21")
    LocalDate date,
    @Schema(description = "Время записи в формате HH:mm", example = "10:30")
    String time,
    @Schema(description = "Момент истечения брони (ISO-8601 UTC)", example = "2026-12-21T09:20:00Z")
    Instant expiresAt) {
}

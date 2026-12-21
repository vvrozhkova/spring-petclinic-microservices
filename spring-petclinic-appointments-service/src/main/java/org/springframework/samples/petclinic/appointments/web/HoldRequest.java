package org.springframework.samples.petclinic.appointments.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

@Schema(description = "Request to hold an appointment slot")
public record HoldRequest(
    @Schema(description = "Vet identifier", example = "1")
    @Min(1) int vetId,
    @Schema(description = "Owner identifier", example = "1")
    @Min(1) int ownerId,
    @Schema(description = "Pet identifier", example = "1")
    @Min(1) int petId,
    @Schema(description = "Appointment date in yyyy-MM-dd format", example = "2026-12-21")
    @NotNull LocalDate date,
    @Schema(description = "Appointment time in HH:mm (24-hour) format", example = "10:30")
    @NotNull @Pattern(regexp = "^([01]\\d|2[0-3]):[0-5]\\d$") String time,
    @Schema(description = "Optional vet display name (max 255 characters)", example = "James Carter")
    @Size(max = 255) String vetName,
    @Schema(description = "Optional pet display name (max 255 characters)", example = "Leo")
    @Size(max = 255) String petName,
    @Schema(description = "Optional owner display name (max 255 characters)", example = "George Franklin")
    @Size(max = 255) String ownerName,
    @Schema(description = "Optional pet type display name (max 255 characters)", example = "cat")
    @Size(max = 255) String petType) {
}

package org.springframework.samples.petclinic.appointments.web;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record HoldRequest(
    @Min(1) int vetId,
    @Min(1) int ownerId,
    @Min(1) int petId,
    @NotNull LocalDate date,
    @NotNull @Pattern(regexp = "^([01]\\d|2[0-3]):[0-5]\\d$") String time,
    @Size(max = 255) String vetName,
    @Size(max = 255) String petName,
    @Size(max = 255) String ownerName,
    @Size(max = 255) String petType) {
}

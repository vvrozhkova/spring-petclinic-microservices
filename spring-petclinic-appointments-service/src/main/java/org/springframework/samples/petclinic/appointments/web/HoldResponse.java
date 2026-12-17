package org.springframework.samples.petclinic.appointments.web;

import java.time.Instant;
import java.time.LocalDate;

public record HoldResponse(
    String holdId,
    int vetId,
    int ownerId,
    int petId,
    LocalDate date,
    String time,
    Instant expiresAt) {
}

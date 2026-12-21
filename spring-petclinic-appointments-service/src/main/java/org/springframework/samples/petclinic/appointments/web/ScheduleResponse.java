package org.springframework.samples.petclinic.appointments.web;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;

import org.springframework.samples.petclinic.appointments.model.Appointment;

@Schema(description = "Vet schedule for a single date")
public record ScheduleResponse(
    @Schema(description = "Vet identifier", example = "1")
    int vetId,
    @Schema(description = "Schedule date in yyyy-MM-dd format", example = "2026-12-21")
    LocalDate date,
    @Schema(description = "BOOKED appointments ordered by appointment time")
    List<Appointment> appointments) {
}

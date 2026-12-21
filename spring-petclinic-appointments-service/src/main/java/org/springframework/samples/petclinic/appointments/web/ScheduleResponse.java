package org.springframework.samples.petclinic.appointments.web;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;

import org.springframework.samples.petclinic.appointments.model.Appointment;

@Schema(description = "Расписание ветеринара на один день")
public record ScheduleResponse(
    @Schema(description = "Идентификатор ветеринара", example = "1")
    int vetId,
    @Schema(description = "Дата расписания в формате yyyy-MM-dd", example = "2026-12-21")
    LocalDate date,
    @Schema(description = "Записи со статусом BOOKED, упорядоченные по времени записи")
    List<Appointment> appointments) {
}

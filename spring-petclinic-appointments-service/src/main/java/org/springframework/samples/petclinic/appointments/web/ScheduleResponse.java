package org.springframework.samples.petclinic.appointments.web;

import java.time.LocalDate;
import java.util.List;

import org.springframework.samples.petclinic.appointments.model.Appointment;

public record ScheduleResponse(int vetId, LocalDate date, List<Appointment> appointments) {
}

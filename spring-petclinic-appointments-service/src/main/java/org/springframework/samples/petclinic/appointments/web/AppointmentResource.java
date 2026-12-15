package org.springframework.samples.petclinic.appointments.web;

import java.time.LocalDate;

import io.micrometer.core.annotation.Timed;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.samples.petclinic.appointments.model.Appointment;
import org.springframework.samples.petclinic.appointments.service.AppointmentService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/appointments")
@Timed("petclinic.appointment")
class AppointmentResource {

    private static final Logger log = LoggerFactory.getLogger(AppointmentResource.class);

    private final AppointmentService appointmentService;

    AppointmentResource(AppointmentService appointmentService) {
        this.appointmentService = appointmentService;
    }

    @PostMapping("/holds")
    @ResponseStatus(HttpStatus.CREATED)
    public HoldResponse createHold(@Valid @RequestBody HoldRequest request) {
        log.info("Creating hold for vet {} at {} {}", request.vetId(), request.date(), request.time());
        return appointmentService.createHold(request);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Appointment confirmHold(@Valid @RequestBody BookAppointmentRequest request) {
        log.info("Confirming appointment hold {}", request.holdId());
        return appointmentService.confirmHold(request);
    }

    @GetMapping
    public ScheduleResponse getSchedule(
        @RequestParam @Min(1) int vetId,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return appointmentService.getSchedule(vetId, date);
    }

    @GetMapping("/{appointmentId}")
    public Appointment getAppointment(@PathVariable @Min(1) int appointmentId) {
        return appointmentService.getAppointment(appointmentId);
    }

    @DeleteMapping("/{appointmentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancelAppointment(
        @PathVariable @Min(1) int appointmentId,
        @RequestParam(required = false) String vetName,
        @RequestParam(required = false) String petName,
        @RequestParam(required = false) String ownerName,
        @RequestParam(required = false) String petType) {
        log.info("Cancelling appointment {}", appointmentId);
        appointmentService.cancel(appointmentId, vetName, petName, ownerName, petType);
    }
}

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
        log.info("[request from api-gateway to appointments-service] POST /appointments/holds: creating hold {}", request);
        HoldResponse response = appointmentService.createHold(request);
        log.info("[response from appointments-service to api-gateway] POST /appointments/holds: hold created {}", response);
        return response;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Appointment confirmHold(@Valid @RequestBody BookAppointmentRequest request) {
        log.info("[request from api-gateway to appointments-service] POST /appointments: confirming hold {}", request);
        Appointment appointment = appointmentService.confirmHold(request);
        log.info("[response from appointments-service to api-gateway] POST /appointments: appointment booked {}", appointment);
        return appointment;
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
        log.info("[request from api-gateway to appointments-service] DELETE /appointments/{}: cancelling appointment", appointmentId);
        appointmentService.cancel(appointmentId, vetName, petName, ownerName, petType);
        log.info("[response from appointments-service to api-gateway] DELETE /appointments/{}: appointment cancelled (204 No Content)",
            appointmentId);
    }
}

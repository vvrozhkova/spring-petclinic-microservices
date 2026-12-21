package org.springframework.samples.petclinic.appointments.web;

import java.time.LocalDate;

import io.micrometer.core.annotation.Timed;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "Appointments", description = "Book and cancel veterinary appointments using slot holds")
class AppointmentResource {

    private static final Logger log = LoggerFactory.getLogger(AppointmentResource.class);

    private final AppointmentService appointmentService;

    AppointmentResource(AppointmentService appointmentService) {
        this.appointmentService = appointmentService;
    }

    @PostMapping("/holds")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Hold an appointment slot",
        description = "Reserves a `(vetId, date, time)` slot in Redis for `petclinic.appointments.hold-ttl-seconds` (default 300 seconds). "
            + "Returns a `holdId` that must be confirmed with `POST /appointments` before it expires.")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Slot held",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = HoldResponse.class))),
        @ApiResponse(responseCode = "400", description = "Request body is missing or invalid"),
        @ApiResponse(responseCode = "409", description = "Slot is already booked or temporarily held by another owner")
    })
    public HoldResponse createHold(@Valid @RequestBody HoldRequest request) {
        log.info("[request from api-gateway to appointments-service] POST /appointments/holds: creating hold {}", request);
        HoldResponse response = appointmentService.createHold(request);
        log.info("[response from appointments-service to api-gateway] POST /appointments/holds: hold created {}", response);
        return response;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Confirm a slot hold and book the appointment",
        description = "Confirms an active hold, creates a `BOOKED` appointment and emits an `AppointmentBooked` event to Kafka topic `petclinic.appointments`. "
            + "The hold is released after confirmation.")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Appointment booked",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = Appointment.class))),
        @ApiResponse(responseCode = "400", description = "Request body is missing or invalid"),
        @ApiResponse(responseCode = "409", description = "Slot is already booked"),
        @ApiResponse(responseCode = "410", description = "Hold not found or expired")
    })
    public Appointment confirmHold(@Valid @RequestBody BookAppointmentRequest request) {
        log.info("[request from api-gateway to appointments-service] POST /appointments: confirming hold {}", request);
        Appointment appointment = appointmentService.confirmHold(request);
        log.info("[response from appointments-service to api-gateway] POST /appointments: appointment booked {}", appointment);
        return appointment;
    }

    @GetMapping
    @Operation(summary = "Get a vet's schedule for a date",
        description = "Returns `BOOKED` appointments for the vet on the given date ordered by appointment time. The response is cached for `petclinic.appointments.schedule-cache-ttl-seconds` (default 60 seconds).")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Schedule returned",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ScheduleResponse.class))),
        @ApiResponse(responseCode = "400", description = "Invalid vetId or date parameter")
    })
    public ScheduleResponse getSchedule(
        @Parameter(description = "Vet identifier", example = "1")
        @RequestParam @Min(1) int vetId,
        @Parameter(description = "Schedule date in yyyy-MM-dd format", example = "2026-12-21")
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return appointmentService.getSchedule(vetId, date);
    }

    @GetMapping("/{appointmentId}")
    @Operation(summary = "Get an appointment by ID",
        description = "Returns the appointment regardless of its status (`BOOKED` or `CANCELLED`).")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Appointment returned",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = Appointment.class))),
        @ApiResponse(responseCode = "400", description = "Invalid appointmentId (must be at least 1)"),
        @ApiResponse(responseCode = "404", description = "Appointment not found")
    })
    public Appointment getAppointment(
        @Parameter(description = "Appointment identifier", example = "1")
        @PathVariable @Min(1) int appointmentId) {
        return appointmentService.getAppointment(appointmentId);
    }

    @DeleteMapping("/{appointmentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Cancel an appointment",
        description = "Marks the appointment as `CANCELLED` and emits an `AppointmentCancelled` event to Kafka topic `petclinic.appointments`. "
            + "Cancelling an already cancelled appointment is idempotent and still returns 204 No Content. "
            + "Optional name query parameters are used only to fill in display names that are missing on the stored appointment.")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Appointment cancelled (or already cancelled)"),
        @ApiResponse(responseCode = "400", description = "Invalid appointmentId (must be at least 1)"),
        @ApiResponse(responseCode = "404", description = "Appointment not found")
    })
    public void cancelAppointment(
        @Parameter(description = "Appointment identifier", example = "1")
        @PathVariable @Min(1) int appointmentId,
        @Parameter(description = "Vet display name used if the stored appointment has none", example = "James Carter")
        @RequestParam(required = false) String vetName,
        @Parameter(description = "Pet display name used if the stored appointment has none", example = "Leo")
        @RequestParam(required = false) String petName,
        @Parameter(description = "Owner display name used if the stored appointment has none", example = "George Franklin")
        @RequestParam(required = false) String ownerName,
        @Parameter(description = "Pet type display name used if the stored appointment has none", example = "cat")
        @RequestParam(required = false) String petType) {
        log.info("[request from api-gateway to appointments-service] DELETE /appointments/{}: cancelling appointment", appointmentId);
        appointmentService.cancel(appointmentId, vetName, petName, ownerName, petType);
        log.info("[response from appointments-service to api-gateway] DELETE /appointments/{}: appointment cancelled (204 No Content)",
            appointmentId);
    }
}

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
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.samples.petclinic.appointments.model.Appointment;
import org.springframework.samples.petclinic.appointments.service.AppointmentService;
import org.springframework.samples.petclinic.auth.AuthPrincipal;
import org.springframework.samples.petclinic.auth.AuthServletFilter;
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
@Tag(name = "Записи", description = "Бронирование и отмена записей к ветеринару через временную бронь слотов. Все эндпоинты требуют bearer-токен; изменять расписание ветеринара может только ADMIN или сам ветеринар (VET)")
class AppointmentResource {

    private static final Logger log = LoggerFactory.getLogger(AppointmentResource.class);

    private final AppointmentService appointmentService;

    AppointmentResource(AppointmentService appointmentService) {
        this.appointmentService = appointmentService;
    }

    @PostMapping("/holds")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Забронировать слот записи",
        description = "Резервирует слот `(vetId, date, time)` в Redis на время `petclinic.appointments.hold-ttl-seconds` (по умолчанию 300 секунд). "
            + "Возвращает `holdId`, который нужно подтвердить через `POST /appointments` до истечения срока. "
            + "Требует bearer-токен: `ADMIN` может бронировать слот в расписании любого ветеринара, `VET` — только в своём расписании (`vetId` должен совпадать с `vetId` из токена).")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Слот забронирован",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = HoldResponse.class))),
        @ApiResponse(responseCode = "400", description = "Тело запроса отсутствует или содержит ошибки"),
        @ApiResponse(responseCode = "401", description = "Токен отсутствует, недействителен или просрочен"),
        @ApiResponse(responseCode = "403", description = "Ветеринар пытается управлять расписанием другого ветеринара"),
        @ApiResponse(responseCode = "409", description = "Слот уже занят или временно забронирован другим владельцем")
    })
    public HoldResponse createHold(@Valid @RequestBody HoldRequest request, HttpServletRequest httpRequest) {
        AuthPrincipal principal = AuthServletFilter.requirePrincipal(httpRequest);
        log.info("[request from api-gateway to appointments-service] POST /appointments/holds: creating hold {}", request);
        HoldResponse response = appointmentService.createHold(request, principal);
        log.info("[response from appointments-service to api-gateway] POST /appointments/holds: hold created {}", response);
        return response;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Подтвердить бронь слота и создать запись",
        description = "Подтверждает активную бронь, создаёт запись со статусом `BOOKED` и отправляет событие `AppointmentBooked` в топик Kafka `petclinic.appointments`. "
            + "После подтверждения бронь освобождается. Требует bearer-токен: `ADMIN` может подтвердить любую бронь, `VET` — только бронь в своём расписании (по `vetId` брони).")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Запись создана",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = Appointment.class))),
        @ApiResponse(responseCode = "400", description = "Тело запроса отсутствует или содержит ошибки"),
        @ApiResponse(responseCode = "401", description = "Токен отсутствует, недействителен или просрочен"),
        @ApiResponse(responseCode = "403", description = "Ветеринар пытается подтвердить бронь в расписании другого ветеринара"),
        @ApiResponse(responseCode = "409", description = "Слот уже занят"),
        @ApiResponse(responseCode = "410", description = "Бронь не найдена или истекла")
    })
    public Appointment confirmHold(@Valid @RequestBody BookAppointmentRequest request, HttpServletRequest httpRequest) {
        AuthPrincipal principal = AuthServletFilter.requirePrincipal(httpRequest);
        log.info("[request from api-gateway to appointments-service] POST /appointments: confirming hold {}", request);
        Appointment appointment = appointmentService.confirmHold(request, principal);
        log.info("[response from appointments-service to api-gateway] POST /appointments: appointment booked {}", appointment);
        return appointment;
    }

    @GetMapping
    @Operation(summary = "Расписание ветеринара на дату",
        description = "Возвращает записи со статусом `BOOKED` для ветеринара на указанную дату, упорядоченные по времени. Ответ кэшируется на `petclinic.appointments.schedule-cache-ttl-seconds` (по умолчанию 60 секунд). Доступно любому аутентифицированному пользователю (`ADMIN` или `VET`) для расписания любого ветеринара.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Расписание возвращено",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ScheduleResponse.class))),
        @ApiResponse(responseCode = "400", description = "Некорректный параметр vetId или date"),
        @ApiResponse(responseCode = "401", description = "Токен отсутствует, недействителен или просрочен")
    })
    public ScheduleResponse getSchedule(
        @Parameter(description = "Идентификатор ветеринара", example = "1")
        @RequestParam @Min(1) int vetId,
        @Parameter(description = "Дата расписания в формате yyyy-MM-dd", example = "2026-12-21")
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return appointmentService.getSchedule(vetId, date);
    }

    @GetMapping("/{appointmentId}")
    @Operation(summary = "Получить запись по ID",
        description = "Возвращает запись независимо от её статуса (`BOOKED` или `CANCELLED`). Доступно любому аутентифицированному пользователю (`ADMIN` или `VET`).")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Запись возвращена",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = Appointment.class))),
        @ApiResponse(responseCode = "400", description = "Некорректный appointmentId (должен быть не меньше 1)"),
        @ApiResponse(responseCode = "401", description = "Токен отсутствует, недействителен или просрочен"),
        @ApiResponse(responseCode = "404", description = "Запись не найдена")
    })
    public Appointment getAppointment(
        @Parameter(description = "Идентификатор записи", example = "1")
        @PathVariable @Min(1) int appointmentId) {
        return appointmentService.getAppointment(appointmentId);
    }

    @DeleteMapping("/{appointmentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Отменить запись",
        description = "Переводит запись в статус `CANCELLED` и отправляет событие `AppointmentCancelled` в топик Kafka `petclinic.appointments`. "
            + "Повторная отмена уже отменённой записи идемпотентна и также возвращает 204 No Content. "
            + "Необязательные query-параметры с именами используются только для заполнения отображаемых имён, которых нет в сохранённой записи. "
            + "Требует bearer-токен: `ADMIN` может отменить любую запись, `VET` — только запись в своём расписании (по `vetId` записи).")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Запись отменена (или уже была отменена)"),
        @ApiResponse(responseCode = "400", description = "Некорректный appointmentId (должен быть не меньше 1)"),
        @ApiResponse(responseCode = "401", description = "Токен отсутствует, недействителен или просрочен"),
        @ApiResponse(responseCode = "403", description = "Ветеринар пытается отменить запись в расписании другого ветеринара"),
        @ApiResponse(responseCode = "404", description = "Запись не найдена")
    })
    public void cancelAppointment(
        @Parameter(description = "Идентификатор записи", example = "1")
        @PathVariable @Min(1) int appointmentId,
        @Parameter(description = "Отображаемое имя ветеринара, если оно не сохранено в записи", example = "James Carter")
        @RequestParam(required = false) String vetName,
        @Parameter(description = "Отображаемое имя питомца, если оно не сохранено в записи", example = "Leo")
        @RequestParam(required = false) String petName,
        @Parameter(description = "Отображаемое имя владельца, если оно не сохранено в записи", example = "George Franklin")
        @RequestParam(required = false) String ownerName,
        @Parameter(description = "Отображаемое название типа питомца, если оно не сохранено в записи", example = "cat")
        @RequestParam(required = false) String petType,
        HttpServletRequest httpRequest) {
        AuthPrincipal principal = AuthServletFilter.requirePrincipal(httpRequest);
        log.info("[request from api-gateway to appointments-service] DELETE /appointments/{}: cancelling appointment", appointmentId);
        appointmentService.cancel(appointmentId, vetName, petName, ownerName, petType, principal);
        log.info("[response from appointments-service to api-gateway] DELETE /appointments/{}: appointment cancelled (204 No Content)",
            appointmentId);
    }
}

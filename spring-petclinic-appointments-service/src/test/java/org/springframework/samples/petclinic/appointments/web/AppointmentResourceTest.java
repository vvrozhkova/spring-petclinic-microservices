package org.springframework.samples.petclinic.appointments.web;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.samples.petclinic.appointments.model.Appointment;
import org.springframework.samples.petclinic.appointments.model.AppointmentStatus;
import org.springframework.samples.petclinic.appointments.service.AppointmentService;
import org.springframework.samples.petclinic.appointments.service.HoldExpiredException;
import org.springframework.samples.petclinic.appointments.service.SlotUnavailableException;
import org.springframework.samples.petclinic.auth.AuthDefaults;
import org.springframework.samples.petclinic.auth.AuthPrincipal;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AppointmentResource.class)
@ActiveProfiles("test")
class AppointmentResourceTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    AppointmentService appointmentService;

    @Test
    void shouldCreateHold() throws Exception {
        given(appointmentService.createHold(any(HoldRequest.class), any(AuthPrincipal.class))).willReturn(
            new HoldResponse("hold-1", 1, 2, 3, LocalDate.of(2026, 12, 20), "10:30",
                Instant.parse("2026-12-15T10:00:00Z")));

        mvc.perform(withAdmin(post("/appointments/holds")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"vetId\":1,\"ownerId\":2,\"petId\":3,\"date\":\"2026-12-20\",\"time\":\"10:30\","
                    + "\"vetName\":\"Dr. Ann Lee\",\"petName\":\"Bella\","
                    + "\"ownerName\":\"Jane Doe\",\"petType\":\"cat\"}")))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.holdId").value("hold-1"))
            .andExpect(jsonPath("$.date").value("2026-12-20"));
    }

    @Test
    void shouldRejectInvalidHoldTime() throws Exception {
        mvc.perform(post("/appointments/holds")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"vetId\":1,\"ownerId\":2,\"petId\":3,\"date\":\"2026-12-20\",\"time\":\"25:99\"}"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturnConflictWhenSlotIsUnavailable() throws Exception {
        given(appointmentService.createHold(any(HoldRequest.class), any(AuthPrincipal.class)))
            .willThrow(new SlotUnavailableException("busy"));

        mvc.perform(withAdmin(post("/appointments/holds")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"vetId\":1,\"ownerId\":2,\"petId\":3,\"date\":\"2026-12-20\",\"time\":\"10:30\"}")))
            .andExpect(status().isConflict());
    }

    @Test
    void shouldConfirmHold() throws Exception {
        Appointment appointment = appointment(7);
        given(appointmentService.confirmHold(any(BookAppointmentRequest.class), any(AuthPrincipal.class)))
            .willReturn(appointment);

        mvc.perform(withAdmin(post("/appointments")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"holdId\":\"hold-1\",\"description\":\"Checkup\"}")))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value(7))
            .andExpect(jsonPath("$.status").value("BOOKED"));
    }

    @Test
    void shouldReturnGoneForExpiredHold() throws Exception {
        given(appointmentService.confirmHold(any(BookAppointmentRequest.class), any(AuthPrincipal.class)))
            .willThrow(new HoldExpiredException("expired"));

        mvc.perform(withAdmin(post("/appointments")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"holdId\":\"hold-1\"}")))
            .andExpect(status().isGone());
    }

    @Test
    void shouldReturnSchedule() throws Exception {
        Appointment appointment = appointment(7);
        given(appointmentService.getSchedule(1, LocalDate.of(2026, 12, 20)))
            .willReturn(new ScheduleResponse(1, LocalDate.of(2026, 12, 20), List.of(appointment)));

        mvc.perform(get("/appointments").param("vetId", "1").param("date", "2026-12-20"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.vetId").value(1))
            .andExpect(jsonPath("$.appointments[0].id").value(7));
    }

    @Test
    void shouldReturnAppointmentById() throws Exception {
        given(appointmentService.getAppointment(7)).willReturn(appointment(7));

        mvc.perform(get("/appointments/7"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(7))
            .andExpect(jsonPath("$.appointmentDate").value("2026-12-20"));
    }

    @Test
    void shouldCancelAppointment() throws Exception {
        mvc.perform(withAdmin(delete("/appointments/7")))
            .andExpect(status().isNoContent());
    }

    @Test
    void shouldPropagateNotFoundOnCancel() throws Exception {
        willThrow(new org.springframework.samples.petclinic.appointments.service.AppointmentNotFoundException("missing"))
            .given(appointmentService).cancel(eq(999), isNull(), isNull(), isNull(), isNull(), any(AuthPrincipal.class));

        mvc.perform(withAdmin(delete("/appointments/999")))
            .andExpect(status().isNotFound());
    }

    @Test
    void shouldRequireAuthenticationForMutations() throws Exception {
        mvc.perform(post("/appointments/holds")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"vetId\":1,\"ownerId\":2,\"petId\":3,\"date\":\"2026-12-20\",\"time\":\"10:30\"}"))
            .andExpect(status().isUnauthorized());
    }

    private static MockHttpServletRequestBuilder withAdmin(MockHttpServletRequestBuilder builder) {
        return builder.requestAttr(AuthDefaults.PRINCIPAL_ATTRIBUTE, AuthPrincipal.admin());
    }

    private static Appointment appointment(int id) {
        Appointment appointment = new Appointment();
        appointment.setId(id);
        appointment.setVetId(1);
        appointment.setOwnerId(2);
        appointment.setPetId(3);
        appointment.setAppointmentDate(LocalDate.of(2026, 12, 20));
        appointment.setAppointmentTime("10:30");
        appointment.setDescription("Checkup");
        appointment.setStatus(AppointmentStatus.BOOKED);
        appointment.setCreatedAt(LocalDateTime.of(2026, 12, 15, 10, 0));
        return appointment;
    }
}

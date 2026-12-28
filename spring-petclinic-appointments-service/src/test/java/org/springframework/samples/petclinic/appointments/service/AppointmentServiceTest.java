package org.springframework.samples.petclinic.appointments.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.samples.petclinic.appointments.config.EventTopics;
import org.springframework.samples.petclinic.appointments.model.Appointment;
import org.springframework.samples.petclinic.appointments.model.AppointmentRepository;
import org.springframework.samples.petclinic.appointments.model.AppointmentStatus;
import org.springframework.samples.petclinic.appointments.outbox.OutboxService;
import org.springframework.samples.petclinic.appointments.service.SlotHoldStore.HoldDetails;
import org.springframework.samples.petclinic.appointments.web.BookAppointmentRequest;
import org.springframework.samples.petclinic.auth.AuthPrincipal;
import org.springframework.samples.petclinic.auth.PetclinicRole;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AppointmentServiceTest {

    @Mock
    AppointmentRepository appointmentRepository;

    @Mock
    SlotHoldStore slotHoldStore;

    @Mock
    ScheduleCache scheduleCache;

    @Mock
    OutboxService outboxService;

    @Mock
    PlatformTransactionManager transactionManager;

    @Mock
    TransactionStatus transactionStatus;

    AppointmentService service;

    @BeforeEach
    void setUp() {
        given(transactionManager.getTransaction(any())).willReturn(transactionStatus);
        given(appointmentRepository.save(any(Appointment.class))).willAnswer(invocation -> {
            Appointment appointment = invocation.getArgument(0);
            if (appointment.getId() == null) {
                appointment.setId(11);
            }
            return appointment;
        });
        service = new AppointmentService(appointmentRepository, slotHoldStore, scheduleCache, outboxService,
            transactionManager, 300, 60);
    }

    @Test
    void shouldIncludeVetAndPetNamesInAppointmentBookedEvent() {
        HoldDetails hold = new HoldDetails("hold-1", 1, 2, 3, "Dr. Ann Lee", "Bella",
            "George Franklin", "cat", "2026-12-20", "10:30", System.currentTimeMillis() + 60_000);
        given(slotHoldStore.findHold("hold-1")).willReturn(Optional.of(hold));
        given(slotHoldStore.isCurrentHold(hold)).willReturn(true);

        Appointment booked = service.confirmHold(new BookAppointmentRequest("hold-1", "Checkup"),
            AuthPrincipal.admin());

        assertEquals("Dr. Ann Lee", booked.getVetName());
        assertEquals("Bella", booked.getPetName());
        assertEquals("George Franklin", booked.getOwnerName());
        assertEquals("cat", booked.getPetType());
        ArgumentCaptor<Map<String, Object>> dataCaptor = mapCaptor();
        verify(outboxService).enqueue(eq(EventTopics.APPOINTMENTS), eq("Appointment"), eq("11"),
            eq("AppointmentBooked"), dataCaptor.capture());
        assertEquals("Dr. Ann Lee", dataCaptor.getValue().get("vetName"));
        assertEquals("Bella", dataCaptor.getValue().get("petName"));
        assertEquals("George Franklin", dataCaptor.getValue().get("ownerName"));
        assertEquals("cat", dataCaptor.getValue().get("petType"));
        assertEquals("2026-12-20", dataCaptor.getValue().get("date"));
        assertEquals("10:30", dataCaptor.getValue().get("time"));
    }

    @Test
    void shouldIncludeStoredVetOwnerAndPetDetailsInAppointmentCancelledEvent() {
        Appointment appointment = appointment(7, "Dr. Ann Lee", "Bella", "George Franklin", "cat");
        given(appointmentRepository.findById(7)).willReturn(Optional.of(appointment));

        service.cancel(7, AuthPrincipal.admin());

        ArgumentCaptor<Map<String, Object>> dataCaptor = mapCaptor();
        verify(outboxService).enqueue(eq(EventTopics.APPOINTMENTS), eq("Appointment"), eq("7"),
            eq("AppointmentCancelled"), dataCaptor.capture());
        assertEquals("Dr. Ann Lee", dataCaptor.getValue().get("vetName"));
        assertEquals("Bella", dataCaptor.getValue().get("petName"));
        assertEquals("George Franklin", dataCaptor.getValue().get("ownerName"));
        assertEquals("cat", dataCaptor.getValue().get("petType"));
    }

    @Test
    void shouldUseProvidedDetailsWhenCancellingLegacyAppointmentWithoutNames() {
        Appointment appointment = appointment(7, null, null, null, null);
        given(appointmentRepository.findById(7)).willReturn(Optional.of(appointment));

        service.cancel(7, "Dr. Ann Lee", "Bella", "George Franklin", "cat", AuthPrincipal.admin());

        ArgumentCaptor<Map<String, Object>> dataCaptor = mapCaptor();
        verify(outboxService).enqueue(eq(EventTopics.APPOINTMENTS), eq("Appointment"), eq("7"),
            eq("AppointmentCancelled"), dataCaptor.capture());
        assertEquals("Dr. Ann Lee", dataCaptor.getValue().get("vetName"));
        assertEquals("Bella", dataCaptor.getValue().get("petName"));
        assertEquals("George Franklin", dataCaptor.getValue().get("ownerName"));
        assertEquals("cat", dataCaptor.getValue().get("petType"));
    }

    @Test
    void shouldLetVetConfirmOwnHoldAndRejectOtherVetHold() {
        HoldDetails ownHold = new HoldDetails("hold-1", 1, 2, 3, "Dr. Ann Lee", "Bella",
            "George Franklin", "cat", "2026-12-20", "10:30", System.currentTimeMillis() + 60_000);
        given(slotHoldStore.findHold("hold-1")).willReturn(Optional.of(ownHold));
        given(slotHoldStore.isCurrentHold(ownHold)).willReturn(true);

        Appointment booked = service.confirmHold(new BookAppointmentRequest("hold-1", "Checkup"),
            vet(1));

        assertEquals(1, booked.getVetId());

        HoldDetails otherHold = new HoldDetails("hold-2", 1, 2, 3, "Dr. Ann Lee", "Bella",
            "George Franklin", "cat", "2026-12-20", "11:00", System.currentTimeMillis() + 60_000);
        given(slotHoldStore.findHold("hold-2")).willReturn(Optional.of(otherHold));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> service.confirmHold(new BookAppointmentRequest("hold-2", "Checkup"), vet(2)));
        assertEquals(403, ex.getStatusCode().value());
    }

    @Test
    void shouldRejectVetCancellingAnotherVetsAppointment() {
        Appointment appointment = appointment(7, "Dr. Ann Lee", "Bella", "George Franklin", "cat");
        given(appointmentRepository.findById(7)).willReturn(Optional.of(appointment));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> service.cancel(7, vet(2)));
        assertEquals(403, ex.getStatusCode().value());

        service.cancel(7, vet(1));
        verify(outboxService).enqueue(eq(EventTopics.APPOINTMENTS), eq("Appointment"), eq("7"),
            eq("AppointmentCancelled"), any());
    }

    private static AuthPrincipal vet(int vetId) {
        return new AuthPrincipal("vet" + vetId, PetclinicRole.VET, vetId, "Vet", "" + vetId);
    }

    @SuppressWarnings("unchecked")
    private static ArgumentCaptor<Map<String, Object>> mapCaptor() {
        return ArgumentCaptor.forClass(Map.class);
    }

    private static Appointment appointment(int id, String vetName, String petName,
        String ownerName, String petType) {
        Appointment appointment = new Appointment();
        appointment.setId(id);
        appointment.setVetId(1);
        appointment.setOwnerId(2);
        appointment.setPetId(3);
        appointment.setVetName(vetName);
        appointment.setPetName(petName);
        appointment.setOwnerName(ownerName);
        appointment.setPetType(petType);
        appointment.setAppointmentDate(LocalDate.of(2026, 12, 20));
        appointment.setAppointmentTime("10:30");
        appointment.setStatus(AppointmentStatus.BOOKED);
        appointment.setCreatedAt(LocalDateTime.of(2026, 12, 15, 10, 0));
        return appointment;
    }
}

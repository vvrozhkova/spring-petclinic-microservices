package org.springframework.samples.petclinic.appointments.model;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface AppointmentRepository extends JpaRepository<Appointment, Integer> {

    boolean existsByVetIdAndAppointmentDateAndAppointmentTimeAndStatus(
        int vetId, LocalDate appointmentDate, String appointmentTime, AppointmentStatus status);

    List<Appointment> findByVetIdAndAppointmentDateAndStatusOrderByAppointmentTimeAsc(
        int vetId, LocalDate appointmentDate, AppointmentStatus status);
}

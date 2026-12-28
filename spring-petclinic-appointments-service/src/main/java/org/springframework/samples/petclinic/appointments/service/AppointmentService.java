package org.springframework.samples.petclinic.appointments.service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.samples.petclinic.appointments.config.EventTopics;
import org.springframework.samples.petclinic.appointments.model.Appointment;
import org.springframework.samples.petclinic.appointments.model.AppointmentRepository;
import org.springframework.samples.petclinic.appointments.model.AppointmentStatus;
import org.springframework.samples.petclinic.appointments.outbox.OutboxService;
import org.springframework.samples.petclinic.appointments.service.SlotHoldStore.HoldDetails;
import org.springframework.samples.petclinic.appointments.web.BookAppointmentRequest;
import org.springframework.samples.petclinic.appointments.web.HoldRequest;
import org.springframework.samples.petclinic.appointments.web.HoldResponse;
import org.springframework.samples.petclinic.appointments.web.ScheduleResponse;
import org.springframework.samples.petclinic.auth.AuthPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AppointmentService {

    private static final Logger LOG = LoggerFactory.getLogger(AppointmentService.class);

    private final AppointmentRepository appointmentRepository;
    private final SlotHoldStore slotHoldStore;
    private final ScheduleCache scheduleCache;
    private final OutboxService outboxService;
    private final TransactionTemplate transactionTemplate;
    private final Duration holdTtl;
    private final long scheduleCacheTtlSeconds;

    public AppointmentService(
        AppointmentRepository appointmentRepository,
        SlotHoldStore slotHoldStore,
        ScheduleCache scheduleCache,
        OutboxService outboxService,
        PlatformTransactionManager transactionManager,
        @Value("${petclinic.appointments.hold-ttl-seconds:300}") long holdTtlSeconds,
        @Value("${petclinic.appointments.schedule-cache-ttl-seconds:60}") long scheduleCacheTtlSeconds) {
        this.appointmentRepository = appointmentRepository;
        this.slotHoldStore = slotHoldStore;
        this.scheduleCache = scheduleCache;
        this.outboxService = outboxService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.holdTtl = Duration.ofSeconds(holdTtlSeconds);
        this.scheduleCacheTtlSeconds = scheduleCacheTtlSeconds;
    }

    public HoldResponse createHold(HoldRequest request, AuthPrincipal principal) {
        requireOwnVet(principal, request.vetId());
        if (appointmentRepository.existsByVetIdAndAppointmentDateAndAppointmentTimeAndStatus(
            request.vetId(), request.date(), request.time(), AppointmentStatus.BOOKED)) {
            throw new SlotUnavailableException("Slot is already booked");
        }
        HoldDetails hold = slotHoldStore.tryHold(request.vetId(), request.ownerId(), request.petId(),
            request.date(), request.time(), cleanName(request.vetName()), cleanName(request.petName()),
            cleanName(request.ownerName()), cleanName(request.petType()), holdTtl)
            .orElseThrow(() -> new SlotUnavailableException("Slot is temporarily held by another owner"));
        LOG.info("[redis] Stored appointment slot hold: {}", hold);
        return new HoldResponse(hold.holdId(), hold.vetId(), hold.ownerId(), hold.petId(),
            hold.localDate(), hold.time(), Instant.ofEpochMilli(hold.expiresAtMillis()));
    }

    public Appointment confirmHold(BookAppointmentRequest request, AuthPrincipal principal) {
        HoldDetails hold = slotHoldStore.findHold(request.holdId())
            .orElseThrow(() -> new HoldExpiredException("Hold not found or expired"));
        requireOwnVet(principal, hold.vetId());
        if (hold.isExpired() || !slotHoldStore.isCurrentHold(hold)) {
            slotHoldStore.release(hold);
            throw new HoldExpiredException("Hold expired");
        }
        try {
            Appointment appointment = transactionTemplate.execute(status -> {
                boolean alreadyBooked = appointmentRepository.existsByVetIdAndAppointmentDateAndAppointmentTimeAndStatus(
                    hold.vetId(), hold.localDate(), hold.time(), AppointmentStatus.BOOKED);
                if (alreadyBooked) {
                    throw new SlotUnavailableException("Slot is already booked");
                }
                Appointment entity = new Appointment();
                entity.setVetId(hold.vetId());
                entity.setOwnerId(hold.ownerId());
                entity.setPetId(hold.petId());
                entity.setVetName(cleanName(hold.vetName()));
                entity.setPetName(cleanName(hold.petName()));
                entity.setOwnerName(cleanName(hold.ownerName()));
                entity.setPetType(cleanName(hold.petType()));
                entity.setAppointmentDate(hold.localDate());
                entity.setAppointmentTime(hold.time());
                entity.setDescription(request.description());
                entity.setStatus(AppointmentStatus.BOOKED);
                Appointment saved = appointmentRepository.save(entity);
                Map<String, Object> data = appointmentEventData(saved);
                data.put("description", saved.getDescription());
                outboxService.enqueue(EventTopics.APPOINTMENTS, "Appointment", String.valueOf(saved.getId()),
                    "AppointmentBooked", data);
                return saved;
            });
            LOG.info("[database] Saved booked appointment; [kafka:{}] queued AppointmentBooked event: {}",
                EventTopics.APPOINTMENTS, appointment);
            return appointment;
        } finally {
            slotHoldStore.release(hold);
            scheduleCache.evict(hold.vetId(), hold.localDate());
        }
    }

    public ScheduleResponse getSchedule(int vetId, LocalDate date) {
        Optional<ScheduleResponse> cached = scheduleCache.get(vetId, date);
        if (cached.isPresent()) {
            return cached.get();
        }
        List<Appointment> appointments = appointmentRepository
            .findByVetIdAndAppointmentDateAndStatusOrderByAppointmentTimeAsc(vetId, date, AppointmentStatus.BOOKED);
        ScheduleResponse schedule = new ScheduleResponse(vetId, date, appointments);
        scheduleCache.put(schedule, scheduleCacheTtlSeconds);
        return schedule;
    }

    public Appointment getAppointment(int id) {
        return appointmentRepository.findById(id)
            .orElseThrow(() -> new AppointmentNotFoundException("Appointment " + id + " not found"));
    }

    public void cancel(int id, AuthPrincipal principal) {
        cancel(id, null, null, null, null, principal);
    }

    public void cancel(int id, String vetName, String petName, String ownerName, String petType,
        AuthPrincipal principal) {
        Appointment cancelled = transactionTemplate.execute(status -> {
            Appointment appointment = appointmentRepository.findById(id)
                .orElseThrow(() -> new AppointmentNotFoundException("Appointment " + id + " not found"));
            requireOwnVet(principal, appointment.getVetId());
            if (appointment.getStatus() == AppointmentStatus.CANCELLED) {
                return appointment;
            }
            if (appointment.getVetName() == null) {
                appointment.setVetName(cleanName(vetName));
            }
            if (appointment.getPetName() == null) {
                appointment.setPetName(cleanName(petName));
            }
            if (appointment.getOwnerName() == null) {
                appointment.setOwnerName(cleanName(ownerName));
            }
            if (appointment.getPetType() == null) {
                appointment.setPetType(cleanName(petType));
            }
            appointment.setStatus(AppointmentStatus.CANCELLED);
            Appointment saved = appointmentRepository.save(appointment);
            Map<String, Object> data = appointmentEventData(saved);
            outboxService.enqueue(EventTopics.APPOINTMENTS, "Appointment", String.valueOf(saved.getId()),
                "AppointmentCancelled", data);
            return saved;
        });
        scheduleCache.evict(cancelled.getVetId(), cancelled.getAppointmentDate());
        LOG.info("[database] Saved cancelled appointment; [kafka:{}] queued AppointmentCancelled event: {}",
            EventTopics.APPOINTMENTS, cancelled);
    }

    private static Map<String, Object> appointmentEventData(Appointment appointment) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("appointmentId", appointment.getId());
        data.put("vetId", appointment.getVetId());
        data.put("ownerId", appointment.getOwnerId());
        data.put("petId", appointment.getPetId());
        data.put("vetName", appointment.getVetName());
        data.put("petName", appointment.getPetName());
        data.put("ownerName", appointment.getOwnerName());
        data.put("petType", appointment.getPetType());
        data.put("date", appointment.getAppointmentDate().toString());
        data.put("time", appointment.getAppointmentTime());
        return data;
    }

    private static void requireOwnVet(AuthPrincipal principal, Integer vetId) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        if (!principal.ownsVet(vetId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "Veterinarians may only manage appointments in their own schedule");
        }
    }

    private static String cleanName(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}

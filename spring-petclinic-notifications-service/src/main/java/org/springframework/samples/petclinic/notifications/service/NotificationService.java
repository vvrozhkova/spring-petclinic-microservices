package org.springframework.samples.petclinic.notifications.service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.samples.petclinic.auth.AuthPrincipal;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

@Service
public class NotificationService {

    private static final Logger LOG = LoggerFactory.getLogger(NotificationService.class);

    static final String DEDUPE_PREFIX = "notifications:dedupe:";
    static final String ITEMS_KEY = "notifications:items";
    static final String UNREAD_KEY = "notifications:unread-count";
    static final String VET_PREFIX = "notifications:vet:";
    static final String ITEMS_SUFFIX = ":items";
    static final String UNREAD_SUFFIX = ":unread-count";
    static final String REMINDERS_KEY = "notifications:reminders";
    static final String REMINDER_PREFIX = "notifications:reminder:";
    static final String APPOINTMENT_REMINDER_PREFIX = "notifications:appointment-reminder:";
    static final String RATE_PREFIX = "notifications:rate:";

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final long dedupeTtlHours;
    private final int maxItems;
    private final int rateLimitPerMinute;
    private final long reminderLeadMinutes;
    private final Duration reminderMappingTtl;

    public NotificationService(
        StringRedisTemplate redis,
        ObjectMapper objectMapper,
        @Value("${petclinic.notifications.dedupe-ttl-hours:24}") long dedupeTtlHours,
        @Value("${petclinic.notifications.max-items:200}") int maxItems,
        @Value("${petclinic.notifications.rate-limit-per-minute:60}") int rateLimitPerMinute,
        @Value("${petclinic.notifications.reminder-lead-minutes:30}") long reminderLeadMinutes,
        @Value("${petclinic.notifications.reminder-mapping-ttl-hours:168}") long reminderMappingTtlHours) {
        this.redis = redis;
        this.objectMapper = objectMapper;
        this.dedupeTtlHours = dedupeTtlHours;
        this.maxItems = maxItems;
        this.rateLimitPerMinute = rateLimitPerMinute;
        this.reminderLeadMinutes = reminderLeadMinutes;
        this.reminderMappingTtl = Duration.ofHours(reminderMappingTtlHours);
    }

    public void handleEvent(String payload) {
        EventEnvelope envelope = objectMapper.readValue(payload, EventEnvelope.class);
        if (envelope.eventId() == null || envelope.eventType() == null) {
            LOG.warn("Ignoring malformed event payload: {}", payload);
            return;
        }
        String dedupeKey = DEDUPE_PREFIX + envelope.eventId();
        Boolean firstDelivery = redis.opsForValue()
            .setIfAbsent(dedupeKey, "1", Duration.ofHours(dedupeTtlHours));
        if (!Boolean.TRUE.equals(firstDelivery)) {
            LOG.debug("Skipping duplicate event {}", envelope.eventId());
            return;
        }
        try {
            if (!withinRateLimit(envelope.eventType())) {
                LOG.warn("Rate limit exceeded for event type {}, dropping event {}",
                    envelope.eventType(), envelope.eventId());
                return;
            }
            String type = switch (envelope.eventType()) {
                case "OwnerCreated" -> {
                    String firstName = value(envelope, "firstName");
                    String lastName = value(envelope, "lastName");
                    storeNotification(envelope, "OWNER_CREATED", "New owner registered",
                        ownerCreatedMessage(firstName, lastName));
                    yield "OWNER_CREATED";
                }
                case "PetCreated" -> {
                    String name = value(envelope, "name");
                    String ownerFirstName = value(envelope, "ownerFirstName");
                    String ownerLastName = value(envelope, "ownerLastName");
                    storeNotification(envelope, "PET_CREATED", "New pet registered",
                        petCreatedMessage(name, ownerFirstName, ownerLastName));
                    yield "PET_CREATED";
                }
                case "VisitCreated" -> {
                    String visitId = value(envelope, "visitId");
                    String petId = value(envelope, "petId");
                    storeNotification(envelope, "VISIT_CREATED", "Visit recorded",
                        "Visit #" + visitId + " recorded for pet #" + petId);
                    yield "VISIT_CREATED";
                }
                case "AppointmentBooked" -> {
                    String appointmentId = value(envelope, "appointmentId");
                    String vetName = value(envelope, "vetName");
                    String ownerName = value(envelope, "ownerName");
                    String petName = value(envelope, "petName");
                    String petType = value(envelope, "petType");
                    String date = value(envelope, "date");
                    String time = value(envelope, "time");
                    storeNotification(envelope, "APPOINTMENT_BOOKED", "Appointment booked",
                        appointmentMessage(vetName, ownerName, petName, petType, date, time));
                    scheduleReminder(envelope, appointmentId, date, time, vetName, ownerName, petName, petType);
                    yield "APPOINTMENT_BOOKED";
                }
                case "AppointmentCancelled" -> {
                    String appointmentId = value(envelope, "appointmentId");
                    String vetName = value(envelope, "vetName");
                    String ownerName = value(envelope, "ownerName");
                    String petName = value(envelope, "petName");
                    String petType = value(envelope, "petType");
                    String date = value(envelope, "date");
                    String time = value(envelope, "time");
                    cancelReminder(appointmentId);
                    storeNotification(envelope, "APPOINTMENT_CANCELLED", "Appointment cancelled",
                        appointmentMessage(vetName, ownerName, petName, petType, date, time) + " was cancelled");
                    yield "APPOINTMENT_CANCELLED";
                }
                default -> {
                    LOG.info("Ignoring unsupported event type {}", envelope.eventType());
                    yield null;
                }
            };
            if (type != null) {
                LOG.info("Processed event {} of type {}", envelope.eventId(), envelope.eventType());
            }
        } catch (RuntimeException ex) {
            redis.delete(dedupeKey);
            throw ex;
        }
    }

    public NotificationFeed getNotifications() {
        return getNotifications(null);
    }

    public NotificationFeed getNotifications(AuthPrincipal principal) {
        Scope scope = scopeFor(principal);
        long unreadCount = getUnreadCount(scope);
        List<String> rawItems = redis.opsForList().range(scope.itemsKey(), 0, maxItems - 1L);
        List<NotificationItem> items = new ArrayList<>();
        if (rawItems != null) {
            for (String raw : rawItems) {
                try {
                    NotificationItem item = objectMapper.readValue(raw, NotificationItem.class);
                    boolean read = item.read() != null ? item.read() : unreadCount == 0;
                    items.add(withRead(withDisplayMessage(item), read));
                } catch (RuntimeException ex) {
                    LOG.warn("Ignoring invalid notification entry", ex);
                }
            }
        }
        return new NotificationFeed(items, unreadCount);
    }

    public long getUnreadCount() {
        return getUnreadCount(new Scope(ITEMS_KEY, UNREAD_KEY));
    }

    public long getUnreadCount(AuthPrincipal principal) {
        return getUnreadCount(scopeFor(principal));
    }

    private long getUnreadCount(Scope scope) {
        String value = redis.opsForValue().get(scope.unreadKey());
        if (value == null) {
            return 0;
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    public boolean markNotificationRead(String notificationId) {
        return markNotificationRead(notificationId, null);
    }

    public boolean markNotificationRead(String notificationId, AuthPrincipal principal) {
        if (notificationId == null || notificationId.isBlank()) {
            return false;
        }
        Scope scope = scopeFor(principal);
        List<String> rawItems = redis.opsForList().range(scope.itemsKey(), 0, maxItems - 1L);
        if (rawItems == null) {
            return false;
        }
        for (int index = 0; index < rawItems.size(); index++) {
            NotificationItem item;
            try {
                item = objectMapper.readValue(rawItems.get(index), NotificationItem.class);
            } catch (RuntimeException ex) {
                LOG.warn("Ignoring invalid notification entry", ex);
                continue;
            }
            if (!notificationId.equals(item.id())) {
                continue;
            }
            if (Boolean.TRUE.equals(item.read())) {
                return true;
            }
            redis.opsForList().set(scope.itemsKey(), index, objectMapper.writeValueAsString(withRead(item, true)));
            decrementUnreadCount(scope);
            LOG.info("Marked notification {} as read in scope {}", notificationId, scope.itemsKey());
            return true;
        }
        return false;
    }

    public void markAllRead() {
        markAllRead(null);
    }

    public void markAllRead(AuthPrincipal principal) {
        Scope scope = scopeFor(principal);
        List<String> rawItems = redis.opsForList().range(scope.itemsKey(), 0, maxItems - 1L);
        if (rawItems != null) {
            for (int index = 0; index < rawItems.size(); index++) {
                try {
                    NotificationItem item = objectMapper.readValue(rawItems.get(index), NotificationItem.class);
                    if (!Boolean.TRUE.equals(item.read())) {
                        redis.opsForList().set(scope.itemsKey(), index,
                            objectMapper.writeValueAsString(withRead(item, true)));
                    }
                } catch (RuntimeException ex) {
                    LOG.warn("Ignoring invalid notification entry", ex);
                }
            }
        }
        redis.opsForValue().set(scope.unreadKey(), "0");
    }

    private void decrementUnreadCount(Scope scope) {
        Long remaining = redis.opsForValue().decrement(scope.unreadKey());
        if (remaining != null && remaining < 0) {
            redis.opsForValue().set(scope.unreadKey(), "0");
        }
    }

    private static Scope scopeFor(AuthPrincipal principal) {
        if (principal != null && principal.isVet() && principal.vetId() != null) {
            return vetScope(principal.vetId());
        }
        return new Scope(ITEMS_KEY, UNREAD_KEY);
    }

    private static Scope vetScope(int vetId) {
        return new Scope(VET_PREFIX + vetId + ITEMS_SUFFIX, VET_PREFIX + vetId + UNREAD_SUFFIX);
    }

    private record Scope(String itemsKey, String unreadKey) {
    }

    private static NotificationItem withDisplayMessage(NotificationItem item) {
        Map<String, Object> data = item.data();
        if (data == null) {
            return item;
        }
        String message = item.message();
        if ("OWNER_CREATED".equals(item.type())) {
            String ownerName = fullName(value(data, "firstName"), value(data, "lastName"));
            if (!ownerName.isEmpty()) {
                message = "Owner " + ownerName + " was created";
            }
        } else if ("PET_CREATED".equals(item.type())) {
            String petName = value(data, "name").trim();
            if (!petName.isEmpty()) {
                String ownerName = fullName(value(data, "ownerFirstName"), value(data, "ownerLastName"));
                message = ownerName.isEmpty()
                    ? "Pet " + petName + " was added"
                    : "Pet " + petName + " added for owner " + ownerName;
            }
        } else if ("APPOINTMENT_BOOKED".equals(item.type())) {
            String date = value(data, "date");
            String time = value(data, "time");
            if (!date.isBlank() || !time.isBlank()) {
                message = appointmentMessage(value(data, "vetName"), value(data, "ownerName"),
                    value(data, "petName"), value(data, "petType"), date, time);
            }
        } else if ("APPOINTMENT_CANCELLED".equals(item.type())) {
            String date = value(data, "date");
            String time = value(data, "time");
            if (!date.isBlank() || !time.isBlank()) {
                message = appointmentMessage(value(data, "vetName"), value(data, "ownerName"),
                    value(data, "petName"), value(data, "petType"), date, time) + " was cancelled";
            }
        } else if ("APPOINTMENT_REMINDER".equals(item.type())) {
            String date = value(data, "date");
            String time = value(data, "time");
            if (!date.isBlank() || !time.isBlank()) {
                message = reminderMessage(value(data, "vetName"), value(data, "ownerName"),
                    value(data, "petName"), value(data, "petType"), date, time);
            }
        }
        if (message.equals(item.message())) {
            return item;
        }
        return new NotificationItem(item.id(), item.eventId(), item.type(), item.title(), message,
            item.createdAt(), data, item.read());
    }

    private static NotificationItem withRead(NotificationItem item, boolean read) {
        return new NotificationItem(
            item.id(),
            item.eventId(),
            item.type(),
            item.title(),
            item.message(),
            item.createdAt(),
            item.data() == null ? Map.of() : item.data(),
            read);
    }

    private static String ownerCreatedMessage(String firstName, String lastName) {
        String ownerName = fullName(firstName, lastName);
        return ownerName.isEmpty() ? "A new owner was created" : "Owner " + ownerName + " was created";
    }

    private static String petCreatedMessage(String petName, String ownerFirstName, String ownerLastName) {
        String trimmedPetName = petName == null ? "" : petName.trim();
        String ownerName = fullName(ownerFirstName, ownerLastName);
        if (trimmedPetName.isEmpty()) {
            return ownerName.isEmpty() ? "A new pet was added" : "A new pet was added for owner " + ownerName;
        }
        return ownerName.isEmpty()
            ? "Pet " + trimmedPetName + " was added"
            : "Pet " + trimmedPetName + " added for owner " + ownerName;
    }

    private static String appointmentMessage(String vetName, String ownerName, String petName,
        String petType, String date, String time) {
        StringBuilder message = new StringBuilder("Appointment");
        appendAppointmentDetails(message, vetName, ownerName, petName, petType, date, time);
        return message.toString();
    }

    private static String reminderMessage(String vetName, String ownerName, String petName,
        String petType, String date, String time) {
        StringBuilder message = new StringBuilder("Reminder: appointment");
        appendAppointmentDetails(message, vetName, ownerName, petName, petType, date, time);
        return message.toString();
    }

    private static void appendAppointmentDetails(StringBuilder message, String vetName, String ownerName,
        String petName, String petType, String date, String time) {
        String pet = petLabel(petName, petType);
        String owner = ownerName == null ? "" : ownerName.trim();
        String vet = vetName == null ? "" : vetName.trim();
        if (!pet.isEmpty()) {
            message.append(" for pet ").append(pet);
            if (!owner.isEmpty()) {
                message.append(", owner ").append(owner);
            }
        } else if (!owner.isEmpty()) {
            message.append(" for owner ").append(owner);
        }
        if (!vet.isEmpty()) {
            message.append(pet.isEmpty() && owner.isEmpty() ? " with " : ", with ").append(vet);
        }
        if (date != null && !date.isBlank()) {
            message.append(" on ").append(date);
        }
        if (time != null && !time.isBlank()) {
            message.append(" at ").append(time);
        }
    }

    private static String petLabel(String petName, String petType) {
        String name = petName == null ? "" : petName.trim();
        String type = petType == null ? "" : petType.trim();
        if (name.isEmpty()) {
            return type;
        }
        return type.isEmpty() ? name : name + " (" + type + ")";
    }

    private static String fullName(String firstName, String lastName) {
        String first = firstName == null ? "" : firstName.trim();
        String last = lastName == null ? "" : lastName.trim();
        return (first + " " + last).trim();
    }

    @Scheduled(
        fixedDelayString = "${petclinic.notifications.reminder-poll-interval-ms:5000}",
        initialDelayString = "${petclinic.notifications.reminder-initial-delay-ms:5000}")
    public void processDueReminders() {
        Set<String> dueEvents = redis.opsForZSet()
            .rangeByScore(REMINDERS_KEY, 0, System.currentTimeMillis(), 0, 50);
        if (dueEvents == null) {
            return;
        }
        for (String eventId : dueEvents) {
            Long removed = redis.opsForZSet().remove(REMINDERS_KEY, eventId);
            if (removed == null || removed == 0) {
                continue;
            }
            String detailKey = REMINDER_PREFIX + eventId;
            String raw = redis.opsForValue().get(detailKey);
            if (raw == null) {
                continue;
            }
            try {
                ReminderDetails details = objectMapper.readValue(raw, ReminderDetails.class);
                NotificationItem item = new NotificationItem(
                    UUID.randomUUID().toString(),
                    details.eventId() + ":reminder",
                    "APPOINTMENT_REMINDER",
                    "Upcoming appointment",
                    reminderMessage(details.vetName(), details.ownerName(), details.petName(),
                        details.petType(), details.date(), details.time()),
                    Instant.now().toString(),
                    reminderData(details));
                pushNotification(item);
                redis.delete(detailKey);
                redis.delete(APPOINTMENT_REMINDER_PREFIX + details.appointmentId());
                LOG.info("Processed reminder for appointment {}", details.appointmentId());
            } catch (RuntimeException ex) {
                LOG.warn("Failed to process reminder for event {}", eventId, ex);
            }
        }
    }

    private void storeNotification(EventEnvelope envelope, String type, String title, String message) {
        NotificationItem item = new NotificationItem(
            UUID.randomUUID().toString(),
            envelope.eventId(),
            type,
            title,
            message,
            envelope.occurredAt(),
            envelope.data() == null ? Map.of() : envelope.data());
        pushNotification(item);
    }

    private void pushNotification(NotificationItem item) {
        pushToScope(new Scope(ITEMS_KEY, UNREAD_KEY), item);
        if (isAppointmentType(item.type())) {
            String vetId = value(item.data(), "vetId");
            if (!vetId.isBlank()) {
                try {
                    pushToScope(vetScope(Integer.parseInt(vetId)), item);
                } catch (NumberFormatException ex) {
                    LOG.warn("Ignoring invalid vetId {} in notification {}", vetId, item.id());
                }
            }
        }
    }

    private static boolean isAppointmentType(String type) {
        return "APPOINTMENT_BOOKED".equals(type)
            || "APPOINTMENT_CANCELLED".equals(type)
            || "APPOINTMENT_REMINDER".equals(type);
    }

    private void pushToScope(Scope scope, NotificationItem item) {
        redis.opsForList().leftPush(scope.itemsKey(), objectMapper.writeValueAsString(item));
        redis.opsForList().trim(scope.itemsKey(), 0, maxItems - 1L);
        redis.opsForValue().increment(scope.unreadKey());
    }

    private void scheduleReminder(EventEnvelope envelope, String appointmentId, String date, String time,
        String vetName, String ownerName, String petName, String petType) {
        try {
            LocalDate appointmentDate = LocalDate.parse(date);
            LocalTime appointmentTime = LocalTime.parse(time);
            Instant appointmentInstant = appointmentDate.atTime(appointmentTime)
                .atZone(ZoneId.systemDefault()).toInstant();
            Instant reminderAt = appointmentInstant.minus(Duration.ofMinutes(reminderLeadMinutes));
            if (reminderAt.isBefore(Instant.now())) {
                reminderAt = Instant.now().plusSeconds(5);
            }
            ReminderDetails details = new ReminderDetails(
                envelope.eventId(),
                appointmentId,
                value(envelope, "vetId"),
                value(envelope, "ownerId"),
                value(envelope, "petId"),
                vetName,
                ownerName,
                petName,
                petType,
                date,
                time,
                reminderAt.toEpochMilli());
            String mappingKey = APPOINTMENT_REMINDER_PREFIX + appointmentId;
            String previousEventId = redis.opsForValue().get(mappingKey);
            if (previousEventId != null && !previousEventId.equals(envelope.eventId())) {
                redis.opsForZSet().remove(REMINDERS_KEY, previousEventId);
                redis.delete(REMINDER_PREFIX + previousEventId);
            }
            redis.opsForValue().set(REMINDER_PREFIX + envelope.eventId(),
                objectMapper.writeValueAsString(details), reminderMappingTtl);
            redis.opsForValue().set(mappingKey, envelope.eventId(), reminderMappingTtl);
            redis.opsForZSet().add(REMINDERS_KEY, envelope.eventId(), reminderAt.toEpochMilli());
        } catch (RuntimeException ex) {
            LOG.warn("Could not schedule reminder for appointment {}", appointmentId, ex);
        }
    }

    private void cancelReminder(String appointmentId) {
        String mappingKey = APPOINTMENT_REMINDER_PREFIX + appointmentId;
        String eventId = redis.opsForValue().get(mappingKey);
        if (eventId == null) {
            return;
        }
        redis.opsForZSet().remove(REMINDERS_KEY, eventId);
        redis.delete(REMINDER_PREFIX + eventId);
        redis.delete(mappingKey);
        LOG.info("Cancelled reminder for appointment {}", appointmentId);
    }

    private boolean withinRateLimit(String scope) {
        long minute = Instant.now().getEpochSecond() / 60;
        String key = RATE_PREFIX + scope + ":" + minute;
        Long count = redis.opsForValue().increment(key);
        if (count != null && count == 1L) {
            redis.expire(key, Duration.ofSeconds(120));
        }
        return count == null || count <= rateLimitPerMinute;
    }

    private static String value(EventEnvelope envelope, String key) {
        return value(envelope.data(), key);
    }

    private static String value(Map<String, Object> data, String key) {
        if (data == null) {
            return "";
        }
        Object value = data.get(key);
        return value == null ? "" : String.valueOf(value);
    }

    private static Map<String, Object> reminderData(ReminderDetails details) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("appointmentId", details.appointmentId());
        data.put("vetId", details.vetId());
        data.put("ownerId", details.ownerId());
        data.put("petId", details.petId());
        data.put("vetName", details.vetName());
        data.put("petName", details.petName());
        data.put("ownerName", details.ownerName());
        data.put("petType", details.petType());
        data.put("date", details.date());
        data.put("time", details.time());
        return data;
    }

    @Schema(description = "Элемент ленты уведомлений")
    public record NotificationItem(
        @Schema(description = "Уникальный идентификатор уведомления", example = "3f1c2a9e-7b8d-4f0a-9c1e-2d3b4a5c6d7e")
        String id,
        @Schema(description = "Идентификатор исходного доменного события", example = "1f0a2b3c-4d5e-6f70-8a9b-0c1d2e3f4a5b")
        String eventId,
        @Schema(description = "Тип уведомления",
            example = "APPOINTMENT_BOOKED",
            allowableValues = {"OWNER_CREATED", "PET_CREATED", "VISIT_CREATED", "APPOINTMENT_BOOKED",
                "APPOINTMENT_CANCELLED", "APPOINTMENT_REMINDER"})
        String type,
        @Schema(description = "Короткий заголовок уведомления", example = "Запись создана")
        String title,
        @Schema(description = "Текст уведомления для пользователя", example = "Запись питомца Leo (кошка), владелец George Franklin, к James Carter на 2026-12-21 в 10:30")
        String message,
        @Schema(description = "Время исходного события (ISO-8601)", example = "2026-12-21T09:15:00Z")
        String createdAt,
        @Schema(description = "Данные полезной нагрузки события")
        Map<String, Object> data,
        @Schema(description = "Признак того, что уведомление отмечено прочитанным", example = "false")
        Boolean read) {

        public NotificationItem(
            String id,
            String eventId,
            String type,
            String title,
            String message,
            String createdAt,
            Map<String, Object> data) {
            this(id, eventId, type, title, message, createdAt, data, false);
        }
    }

    @Schema(description = "Лента уведомлений со счётчиком непрочитанных")
    public record NotificationFeed(
        @Schema(description = "Уведомления от новых к старым")
        List<NotificationItem> items,
        @Schema(description = "Количество непрочитанных уведомлений", example = "5")
        long unreadCount) {
    }

    record ReminderDetails(
        String eventId,
        String appointmentId,
        String vetId,
        String ownerId,
        String petId,
        String vetName,
        String ownerName,
        String petName,
        String petType,
        String date,
        String time,
        long reminderAtMillis) {
    }
}

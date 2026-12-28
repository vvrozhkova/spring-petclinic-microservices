package org.springframework.samples.petclinic.notifications.service;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.ListOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.samples.petclinic.auth.AuthPrincipal;
import org.springframework.samples.petclinic.auth.PetclinicRole;
import org.springframework.samples.petclinic.notifications.service.NotificationService.NotificationFeed;
import org.springframework.samples.petclinic.notifications.service.NotificationService.NotificationItem;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class NotificationServiceTest {

    @Mock
    StringRedisTemplate redis;

    @Mock
    ValueOperations<String, String> valueOperations;

    @Mock
    ListOperations<String, String> listOperations;

    ObjectMapper objectMapper = new ObjectMapper();

    NotificationService service;

    @BeforeEach
    void setUp() {
        given(redis.opsForValue()).willReturn(valueOperations);
        given(redis.opsForList()).willReturn(listOperations);
        service = new NotificationService(redis, objectMapper, 24, 200, 60, 30, 168);
    }

    @Test
    void shouldMarkSingleNotificationReadAndDecrementUnreadCount() {
        String rawUnread = objectMapper.writeValueAsString(item("n-1", "Appointment booked", false));
        String rawRead = objectMapper.writeValueAsString(item("n-2", "Visit recorded", true));
        given(listOperations.range(NotificationService.ITEMS_KEY, 0, 199))
            .willReturn(List.of(rawUnread, rawRead));
        given(valueOperations.decrement(NotificationService.UNREAD_KEY)).willReturn(0L);

        boolean marked = service.markNotificationRead("n-1");

        assertTrue(marked);
        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(listOperations).set(eq(NotificationService.ITEMS_KEY), eq(0L), jsonCaptor.capture());
        NotificationItem updated = objectMapper.readValue(jsonCaptor.getValue(), NotificationItem.class);
        assertEquals("n-1", updated.id());
        assertTrue(updated.read());
        verify(valueOperations).decrement(NotificationService.UNREAD_KEY);
    }

    @Test
    void shouldNotDecrementUnreadCountWhenNotificationAlreadyRead() {
        String rawRead = objectMapper.writeValueAsString(item("n-1", "Appointment booked", true));
        given(listOperations.range(NotificationService.ITEMS_KEY, 0, 199)).willReturn(List.of(rawRead));

        boolean marked = service.markNotificationRead("n-1");

        assertTrue(marked);
        verify(listOperations, never()).set(eq(NotificationService.ITEMS_KEY), eq(0L), org.mockito.ArgumentMatchers.anyString());
        verify(valueOperations, never()).decrement(NotificationService.UNREAD_KEY);
    }

    @Test
    void shouldMarkAllNotificationsRead() {
        String rawUnread = objectMapper.writeValueAsString(item("n-1", "Appointment booked", false));
        String legacyRead = "{\"id\":\"n-2\",\"eventId\":\"e-2\",\"type\":\"VISIT_CREATED\","
            + "\"title\":\"Visit recorded\",\"message\":\"Visit #1 recorded\",\"createdAt\":\"2026-12-15T09:00:00Z\","
            + "\"data\":{}}";
        given(listOperations.range(NotificationService.ITEMS_KEY, 0, 199))
            .willReturn(List.of(rawUnread, legacyRead));

        service.markAllRead();

        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(listOperations).set(eq(NotificationService.ITEMS_KEY), eq(0L), jsonCaptor.capture());
        verify(listOperations).set(eq(NotificationService.ITEMS_KEY), eq(1L), jsonCaptor.capture());
        for (String json : jsonCaptor.getAllValues()) {
            assertTrue(objectMapper.readValue(json, NotificationItem.class).read());
        }
        verify(valueOperations).set(NotificationService.UNREAD_KEY, "0");
    }

    @Test
    void shouldTreatLegacyItemsAsReadWhenUnreadCountIsZero() {
        String legacy = "{\"id\":\"n-1\",\"eventId\":\"e-1\",\"type\":\"VISIT_CREATED\","
            + "\"title\":\"Visit recorded\",\"message\":\"Visit #1 recorded\",\"createdAt\":\"2026-12-15T09:00:00Z\","
            + "\"data\":{}}";
        given(valueOperations.get(NotificationService.UNREAD_KEY)).willReturn("0");
        given(listOperations.range(NotificationService.ITEMS_KEY, 0, 199)).willReturn(List.of(legacy));

        NotificationFeed feed = service.getNotifications();

        assertEquals(0, feed.unreadCount());
        assertEquals(1, feed.items().size());
        assertTrue(feed.items().get(0).read());
    }

    @Test
    void shouldUseOwnerNameInOwnerCreatedNotification() {
        given(valueOperations.setIfAbsent(
            eq("notifications:dedupe:evt-owner"), eq("1"), eq(Duration.ofHours(24)))).willReturn(true);
        given(valueOperations.increment(anyString())).willReturn(1L);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("ownerId", 7);
        data.put("firstName", "Jane");
        data.put("lastName", "Doe");
        EventEnvelope envelope = new EventEnvelope("evt-owner", "OwnerCreated",
            "2026-12-15T10:00:00Z", "Owner", "7", data);

        service.handleEvent(objectMapper.writeValueAsString(envelope));

        NotificationItem item = capturedPushedNotification();
        assertEquals("Owner Jane Doe was created", item.message());
    }

    @Test
    void shouldUsePetAndOwnerNamesInPetCreatedNotification() {
        given(valueOperations.setIfAbsent(
            eq("notifications:dedupe:evt-pet"), eq("1"), eq(Duration.ofHours(24)))).willReturn(true);
        given(valueOperations.increment(anyString())).willReturn(1L);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("petId", 3);
        data.put("ownerId", 7);
        data.put("ownerFirstName", "Jane");
        data.put("ownerLastName", "Doe");
        data.put("name", "Bella");
        EventEnvelope envelope = new EventEnvelope("evt-pet", "PetCreated",
            "2026-12-15T10:00:00Z", "Pet", "3", data);

        service.handleEvent(objectMapper.writeValueAsString(envelope));

        NotificationItem item = capturedPushedNotification();
        assertEquals("Pet Bella added for owner Jane Doe", item.message());
    }

    @Test
    void shouldRenderLegacyPetNotificationWithoutOrdinalNumbers() {
        String legacy = "{\"id\":\"n-1\",\"eventId\":\"e-1\",\"type\":\"PET_CREATED\","
            + "\"title\":\"New pet registered\",\"message\":\"Pet Bella (#3) added for owner #7\","
            + "\"createdAt\":\"2026-12-15T09:00:00Z\",\"data\":{\"petId\":3,\"ownerId\":7,\"name\":\"Bella\"}}";
        given(valueOperations.get(NotificationService.UNREAD_KEY)).willReturn("0");
        given(listOperations.range(NotificationService.ITEMS_KEY, 0, 199)).willReturn(List.of(legacy));

        NotificationFeed feed = service.getNotifications();

        assertEquals("Pet Bella was added", feed.items().get(0).message());
    }

    @Test
    void shouldUseVetAndPetNamesInAppointmentBookedNotification() {
        given(valueOperations.setIfAbsent(
            eq("notifications:dedupe:evt-booked"), eq("1"), eq(Duration.ofHours(24)))).willReturn(true);
        given(valueOperations.increment(anyString())).willReturn(1L);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("appointmentId", 9);
        data.put("vetId", 1);
        data.put("ownerId", 2);
        data.put("petId", 3);
        data.put("vetName", "Dr. Ann Lee");
        data.put("petName", "Bella");
        data.put("ownerName", "Jane Doe");
        data.put("petType", "cat");
        data.put("date", "2026-12-20");
        data.put("time", "10:30");
        EventEnvelope envelope = new EventEnvelope("evt-booked", "AppointmentBooked",
            "2026-12-15T10:00:00Z", "Appointment", "9", data);

        service.handleEvent(objectMapper.writeValueAsString(envelope));

        NotificationItem item = capturedPushedNotification();
        assertEquals("Appointment for pet Bella (cat), owner Jane Doe, with Dr. Ann Lee on 2026-12-20 at 10:30",
            item.message());
    }

    @Test
    void shouldUseVetAndPetNamesInAppointmentCancelledNotification() {
        given(valueOperations.setIfAbsent(
            eq("notifications:dedupe:evt-cancelled"), eq("1"), eq(Duration.ofHours(24)))).willReturn(true);
        given(valueOperations.increment(anyString())).willReturn(1L);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("appointmentId", 9);
        data.put("vetId", 1);
        data.put("ownerId", 2);
        data.put("petId", 3);
        data.put("vetName", "Dr. Ann Lee");
        data.put("petName", "Bella");
        data.put("ownerName", "Jane Doe");
        data.put("petType", "cat");
        data.put("date", "2026-12-20");
        data.put("time", "10:30");
        EventEnvelope envelope = new EventEnvelope("evt-cancelled", "AppointmentCancelled",
            "2026-12-15T10:00:00Z", "Appointment", "9", data);

        service.handleEvent(objectMapper.writeValueAsString(envelope));

        NotificationItem item = capturedPushedNotification();
        assertEquals("Appointment for pet Bella (cat), owner Jane Doe, with Dr. Ann Lee on 2026-12-20 at 10:30 was cancelled",
            item.message());
    }

    @Test
    void shouldRenderLegacyAppointmentNotificationsWithoutOrdinalNumbers() {
        String legacyBooked = "{\"id\":\"n-1\",\"eventId\":\"e-1\",\"type\":\"APPOINTMENT_BOOKED\","
            + "\"title\":\"Appointment booked\",\"message\":\"Appointment #9 for pet #3 on 2026-12-20 at 10:30\","
            + "\"createdAt\":\"2026-12-15T09:00:00Z\",\"data\":{\"appointmentId\":9,\"petId\":3,"
            + "\"date\":\"2026-12-20\",\"time\":\"10:30\"}}";
        String legacyCancelled = "{\"id\":\"n-2\",\"eventId\":\"e-2\",\"type\":\"APPOINTMENT_CANCELLED\","
            + "\"title\":\"Appointment cancelled\",\"message\":\"Appointment #9 on 2026-12-20 at 10:30 was cancelled\","
            + "\"createdAt\":\"2026-12-15T09:05:00Z\",\"data\":{\"appointmentId\":9,"
            + "\"date\":\"2026-12-20\",\"time\":\"10:30\"}}";
        given(valueOperations.get(NotificationService.UNREAD_KEY)).willReturn("0");
        given(listOperations.range(NotificationService.ITEMS_KEY, 0, 199))
            .willReturn(List.of(legacyBooked, legacyCancelled));

        NotificationFeed feed = service.getNotifications();

        assertEquals("Appointment on 2026-12-20 at 10:30", feed.items().get(0).message());
        assertEquals("Appointment on 2026-12-20 at 10:30 was cancelled", feed.items().get(1).message());
    }

    @Test
    void shouldPushAppointmentEventsToAdminAndOnlyMatchingVetScope() {
        given(valueOperations.setIfAbsent(
            eq("notifications:dedupe:evt-booked"), eq("1"), eq(Duration.ofHours(24)))).willReturn(true);
        given(valueOperations.increment(anyString())).willReturn(1L);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("appointmentId", 9);
        data.put("vetId", 1);
        data.put("ownerId", 2);
        data.put("petId", 3);
        data.put("vetName", "Dr. Ann Lee");
        data.put("petName", "Bella");
        data.put("ownerName", "Jane Doe");
        data.put("petType", "cat");
        data.put("date", "2026-12-20");
        data.put("time", "10:30");
        EventEnvelope envelope = new EventEnvelope("evt-booked", "AppointmentBooked",
            "2026-12-15T10:00:00Z", "Appointment", "9", data);

        service.handleEvent(objectMapper.writeValueAsString(envelope));

        verify(listOperations).leftPush(eq(NotificationService.ITEMS_KEY), anyString());
        verify(listOperations).leftPush(eq("notifications:vet:1:items"), anyString());
        verify(listOperations, never()).leftPush(eq("notifications:vet:2:items"), anyString());
        verify(valueOperations).increment(NotificationService.UNREAD_KEY);
        verify(valueOperations).increment("notifications:vet:1:unread-count");
    }

    @Test
    void shouldKeepOwnerCreationNotificationsOnlyForAdmin() {
        given(valueOperations.setIfAbsent(
            eq("notifications:dedupe:evt-owner"), eq("1"), eq(Duration.ofHours(24)))).willReturn(true);
        given(valueOperations.increment(anyString())).willReturn(1L);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("ownerId", 7);
        data.put("vetId", 1);
        data.put("firstName", "Jane");
        data.put("lastName", "Doe");
        EventEnvelope envelope = new EventEnvelope("evt-owner", "OwnerCreated",
            "2026-12-15T10:00:00Z", "Owner", "7", data);

        service.handleEvent(objectMapper.writeValueAsString(envelope));

        verify(listOperations).leftPush(eq(NotificationService.ITEMS_KEY), anyString());
        verify(listOperations, never()).leftPush(argThat(key -> key != null && key.startsWith("notifications:vet:")),
            anyString());
    }

    @Test
    void shouldReadAndMarkVetScopedNotificationsFromVetKeys() {
        AuthPrincipal vet = new AuthPrincipal("jamescarter", PetclinicRole.VET, 1, "James", "Carter");
        String raw = objectMapper.writeValueAsString(new NotificationItem("n-1", "e-1",
            "APPOINTMENT_BOOKED", "Appointment booked", "Appointment #9 booked",
            "2026-12-15T10:00:00Z", Map.of("vetId", 1, "appointmentId", 9), false));
        given(valueOperations.get("notifications:vet:1:unread-count")).willReturn("1");
        given(listOperations.range("notifications:vet:1:items", 0, 199)).willReturn(List.of(raw));

        NotificationFeed feed = service.getNotifications(vet);
        assertEquals(1, feed.items().size());
        assertEquals(1, feed.unreadCount());
        verify(listOperations, never()).range(eq(NotificationService.ITEMS_KEY), eq(0L), eq(199L));
        verify(valueOperations, never()).get(NotificationService.UNREAD_KEY);

        given(listOperations.range("notifications:vet:1:items", 0, 199)).willReturn(List.of(raw));
        given(valueOperations.decrement("notifications:vet:1:unread-count")).willReturn(0L);

        assertTrue(service.markNotificationRead("n-1", vet));
        verify(listOperations).set(eq("notifications:vet:1:items"), eq(0L), anyString());
        verify(valueOperations).decrement("notifications:vet:1:unread-count");
        verify(valueOperations, never()).decrement(NotificationService.UNREAD_KEY);
    }

    private NotificationItem capturedPushedNotification() {
        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(listOperations).leftPush(eq(NotificationService.ITEMS_KEY), jsonCaptor.capture());
        return objectMapper.readValue(jsonCaptor.getValue(), NotificationItem.class);
    }

    private static NotificationItem item(String id, String title, boolean read) {
        return new NotificationItem(id, "event-" + id, "APPOINTMENT_BOOKED", title,
            "Message for " + id, "2026-12-15T10:00:00Z", Map.of("appointmentId", 1), read);
    }
}

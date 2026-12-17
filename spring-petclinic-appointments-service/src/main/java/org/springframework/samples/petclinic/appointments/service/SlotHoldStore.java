package org.springframework.samples.petclinic.appointments.service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.core.style.ToStringCreator;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class SlotHoldStore {

    private static final String SLOT_PREFIX = "petclinic:appointments:slot:";
    private static final String HOLD_PREFIX = "petclinic:appointments:hold:";
    private static final DefaultRedisScript<Long> RELEASE_SCRIPT = new DefaultRedisScript<>(
        "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end",
        Long.class);

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    public SlotHoldStore(StringRedisTemplate redis, ObjectMapper objectMapper) {
        this.redis = redis;
        this.objectMapper = objectMapper;
    }

    public Optional<HoldDetails> tryHold(int vetId, int ownerId, int petId, LocalDate date, String time,
        String vetName, String petName, String ownerName, String petType, Duration ttl) {
        String holdId = UUID.randomUUID().toString();
        long expiresAtMillis = Instant.now().plus(ttl).toEpochMilli();
        HoldDetails details = new HoldDetails(holdId, vetId, ownerId, petId, vetName, petName, ownerName, petType,
            date.toString(), time, expiresAtMillis);
        String slotKey = slotKey(vetId, date, time);
        Boolean acquired = redis.opsForValue().setIfAbsent(slotKey, holdId, ttl);
        if (!Boolean.TRUE.equals(acquired)) {
            return Optional.empty();
        }
        try {
            redis.opsForValue().set(holdKey(holdId), objectMapper.writeValueAsString(details), ttl);
        } catch (RuntimeException ex) {
            redis.delete(slotKey);
            throw ex;
        }
        return Optional.of(details);
    }

    public Optional<HoldDetails> findHold(String holdId) {
        String value = redis.opsForValue().get(holdKey(holdId));
        if (value == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(objectMapper.readValue(value, HoldDetails.class));
        } catch (RuntimeException ex) {
            return Optional.empty();
        }
    }

    public boolean isCurrentHold(HoldDetails details) {
        String current = redis.opsForValue().get(slotKey(details.vetId(), LocalDate.parse(details.date()), details.time()));
        return details.holdId().equals(current);
    }

    public void release(HoldDetails details) {
        String slotKey = slotKey(details.vetId(), LocalDate.parse(details.date()), details.time());
        redis.execute(RELEASE_SCRIPT, List.of(slotKey), details.holdId());
        redis.delete(holdKey(details.holdId()));
    }

    static String slotKey(int vetId, LocalDate date, String time) {
        return SLOT_PREFIX + vetId + ":" + date + ":" + time;
    }

    private static String holdKey(String holdId) {
        return HOLD_PREFIX + holdId;
    }

    public record HoldDetails(
        String holdId,
        int vetId,
        int ownerId,
        int petId,
        String vetName,
        String petName,
        String ownerName,
        String petType,
        String date,
        String time,
        long expiresAtMillis) {

        public LocalDate localDate() {
            return LocalDate.parse(date);
        }

        public boolean isExpired() {
            return Instant.now().toEpochMilli() > expiresAtMillis;
        }

        @Override
        public String toString() {
            return new ToStringCreator(this)
                .append("holdId", this.holdId)
                .append("vetId", this.vetId)
                .append("vetName", this.vetName)
                .append("ownerId", this.ownerId)
                .append("ownerName", this.ownerName)
                .append("petId", this.petId)
                .append("petName", this.petName)
                .append("petType", this.petType)
                .append("date", this.date)
                .append("time", this.time)
                .append("expiresAt", Instant.ofEpochMilli(this.expiresAtMillis))
                .toString();
        }
    }
}

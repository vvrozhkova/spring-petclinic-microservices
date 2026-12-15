package org.springframework.samples.petclinic.appointments.service;

import java.time.LocalDate;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.samples.petclinic.appointments.web.ScheduleResponse;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class ScheduleCache {

    private static final Logger LOG = LoggerFactory.getLogger(ScheduleCache.class);
    private static final String PREFIX = "petclinic:appointments:schedule:";

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    public ScheduleCache(StringRedisTemplate redis, ObjectMapper objectMapper) {
        this.redis = redis;
        this.objectMapper = objectMapper;
    }

    public Optional<ScheduleResponse> get(int vetId, LocalDate date) {
        String value = redis.opsForValue().get(key(vetId, date));
        if (value == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(objectMapper.readValue(value, ScheduleResponse.class));
        } catch (RuntimeException ex) {
            LOG.warn("Ignoring invalid schedule cache entry for vet {} on {}", vetId, date, ex);
            return Optional.empty();
        }
    }

    public void put(ScheduleResponse schedule, long ttlSeconds) {
        redis.opsForValue().set(key(schedule.vetId(), schedule.date()),
            objectMapper.writeValueAsString(schedule), java.time.Duration.ofSeconds(ttlSeconds));
    }

    public void evict(int vetId, LocalDate date) {
        redis.delete(key(vetId, date));
    }

    private static String key(int vetId, LocalDate date) {
        return PREFIX + vetId + ":" + date;
    }
}

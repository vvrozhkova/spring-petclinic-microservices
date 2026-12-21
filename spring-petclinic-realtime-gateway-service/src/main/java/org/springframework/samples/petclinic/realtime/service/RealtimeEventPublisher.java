package org.springframework.samples.petclinic.realtime.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.samples.petclinic.realtime.config.RealtimeProperties;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

@Service
public class RealtimeEventPublisher {

    private static final Logger LOG = LoggerFactory.getLogger(RealtimeEventPublisher.class);

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final RealtimeProperties properties;

    public RealtimeEventPublisher(StringRedisTemplate redis, ObjectMapper objectMapper, RealtimeProperties properties) {
        this.redis = redis;
        this.objectMapper = objectMapper;
        this.properties = properties;
    }

    public void publish(ScheduleChange change) {
        String payload = objectMapper.writeValueAsString(change);
        redis.convertAndSend(properties.channel(), payload);
        LOG.info("[redis:{}] Published schedule change: {}", properties.channel(), change);
    }
}

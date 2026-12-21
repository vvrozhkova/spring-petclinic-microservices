package org.springframework.samples.petclinic.realtime.service;

import java.nio.charset.StandardCharsets;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.samples.petclinic.realtime.config.RealtimeProperties;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class RealtimeMessageListener implements MessageListener {

    private static final Logger LOG = LoggerFactory.getLogger(RealtimeMessageListener.class);

    private final ObjectMapper objectMapper;
    private final RealtimeBroadcaster broadcaster;
    private final RealtimeProperties properties;
    private final RealtimeMetrics metrics;

    RealtimeMessageListener(
        ObjectMapper objectMapper,
        RealtimeBroadcaster broadcaster,
        RealtimeProperties properties,
        RealtimeMetrics metrics) {
        this.objectMapper = objectMapper;
        this.broadcaster = broadcaster;
        this.properties = properties;
        this.metrics = metrics;
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        String payload = new String(message.getBody(), StandardCharsets.UTF_8);
        LOG.info("[request from redis to realtime-gateway-service] [redis:{}] Received schedule change: {}",
            properties.channel(), payload);
        try {
            ScheduleChange change = objectMapper.readValue(payload, ScheduleChange.class);
            broadcaster.broadcast(change);
            LOG.info("[response from realtime-gateway-service to redis] [redis:{}] Processed schedule change: {}",
                properties.channel(), change);
        } catch (RuntimeException ex) {
            metrics.incrementErrors();
            LOG.error("[response from realtime-gateway-service to redis] [redis:{}] Failed to process schedule change: {}, error: {}",
                properties.channel(), payload, ex.toString(), ex);
        }
    }
}

package org.springframework.samples.petclinic.notifications.service;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.samples.petclinic.notifications.config.EventTopics;
import org.springframework.stereotype.Component;

@Component
class KafkaNotificationListener {

    private static final Logger LOG = LoggerFactory.getLogger(KafkaNotificationListener.class);

    private final NotificationService notificationService;

    KafkaNotificationListener(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @KafkaListener(
        topics = { EventTopics.OWNERS, EventTopics.PETS, EventTopics.VISITS, EventTopics.APPOINTMENTS },
        groupId = "${spring.kafka.consumer.group-id:petclinic-notifications}")
    public void onEvent(ConsumerRecord<String, String> record) {
        String source = sourceService(record.topic());
        LOG.info("[request from {} to notifications-service] {}: handling notification event {}",
            source, record.topic(), record.value());
        try {
            notificationService.handleEvent(record.value());
            LOG.info("[response from notifications-service to {}] {}: notification event processed",
                source, record.topic());
        } catch (RuntimeException ex) {
            LOG.error("[response from notifications-service to {}] {}: failed to handle notification event, will retry: {}",
                source, record.topic(), record.value(), ex);
            throw ex;
        }
    }

    private static String sourceService(String topic) {
        return switch (topic) {
            case EventTopics.OWNERS, EventTopics.PETS -> "customers-service";
            case EventTopics.VISITS -> "visits-service";
            case EventTopics.APPOINTMENTS -> "appointments-service";
            default -> "unknown-service";
        };
    }
}

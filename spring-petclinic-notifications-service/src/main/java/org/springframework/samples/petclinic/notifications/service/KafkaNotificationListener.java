package org.springframework.samples.petclinic.notifications.service;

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
    public void onEvent(String payload) {
        try {
            notificationService.handleEvent(payload);
        } catch (RuntimeException ex) {
            LOG.error("Failed to handle notification event, will retry: {}", payload, ex);
            throw ex;
        }
    }
}

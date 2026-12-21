package org.springframework.samples.petclinic.customers.outbox;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "petclinic.outbox", name = "enabled", havingValue = "true", matchIfMissing = true)
public class OutboxPublisher {

    private static final Logger LOG = LoggerFactory.getLogger(OutboxPublisher.class);

    private final OutboxEventRepository outboxEventRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;

    public OutboxPublisher(OutboxEventRepository outboxEventRepository, KafkaTemplate<String, String> kafkaTemplate) {
        this.outboxEventRepository = outboxEventRepository;
        this.kafkaTemplate = kafkaTemplate;
    }

    @Scheduled(
        fixedDelayString = "${petclinic.outbox.poll-interval-ms:2000}",
        initialDelayString = "${petclinic.outbox.initial-delay-ms:2000}")
    public void publishPending() {
        List<OutboxEvent> pending = outboxEventRepository.findTop50ByPublishedAtIsNullOrderByIdAsc();
        for (OutboxEvent event : pending) {
            try {
                kafkaTemplate.send(event.getTopic(), event.getAggregateId(), event.getPayload())
                    .get(5, TimeUnit.SECONDS);
                event.setPublishedAt(Instant.now());
                outboxEventRepository.save(event);
                LOG.info("[kafka:{}] Published outbox event {} of type {} for aggregate {}",
                    event.getTopic(), event.getEventId(), event.getEventType(), event.getAggregateId());
            } catch (Exception ex) {
                LOG.warn("[kafka:{}] Failed to publish outbox event {} of type {} for aggregate {}, will retry: {}",
                    event.getTopic(), event.getEventId(), event.getEventType(), event.getAggregateId(), ex.toString());
                break;
            }
        }
    }
}

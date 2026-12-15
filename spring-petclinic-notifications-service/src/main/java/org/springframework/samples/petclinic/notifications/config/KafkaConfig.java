package org.springframework.samples.petclinic.notifications.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
class KafkaConfig {

    @Bean
    NewTopic ownersTopic() {
        return TopicBuilder.name(EventTopics.OWNERS).partitions(1).replicas(1).build();
    }

    @Bean
    NewTopic petsTopic() {
        return TopicBuilder.name(EventTopics.PETS).partitions(1).replicas(1).build();
    }

    @Bean
    NewTopic visitsTopic() {
        return TopicBuilder.name(EventTopics.VISITS).partitions(1).replicas(1).build();
    }

    @Bean
    NewTopic appointmentsTopic() {
        return TopicBuilder.name(EventTopics.APPOINTMENTS).partitions(1).replicas(1).build();
    }
}

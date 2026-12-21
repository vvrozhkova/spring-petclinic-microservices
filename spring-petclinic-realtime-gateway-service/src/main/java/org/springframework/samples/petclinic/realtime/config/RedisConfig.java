package org.springframework.samples.petclinic.realtime.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.samples.petclinic.realtime.service.RealtimeMessageListener;

@Configuration
class RedisConfig {

    @Bean
    RedisMessageListenerContainer realtimeRedisListenerContainer(
        RedisConnectionFactory connectionFactory,
        RealtimeMessageListener listener,
        RealtimeProperties properties) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(connectionFactory);
        container.addMessageListener(listener, new ChannelTopic(properties.channel()));
        return container;
    }
}

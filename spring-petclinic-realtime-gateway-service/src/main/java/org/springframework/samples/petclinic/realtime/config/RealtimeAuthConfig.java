package org.springframework.samples.petclinic.realtime.config;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.samples.petclinic.auth.TokenService;

@Configuration
public class RealtimeAuthConfig {

    @Bean
    TokenService tokenService(
        @Value("${petclinic.auth.jwt-secret}") String secret,
        @Value("${petclinic.auth.token-ttl-minutes:480}") long ttlMinutes) {
        return new TokenService(secret, Duration.ofMinutes(ttlMinutes));
    }
}

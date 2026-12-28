package org.springframework.samples.petclinic.vets.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.samples.petclinic.auth.PasswordHasher;
import org.springframework.samples.petclinic.auth.TokenService;

import java.time.Duration;

@Configuration
public class VetsSecurityConfig {

    @Bean
    TokenService tokenService(
        @Value("${petclinic.auth.jwt-secret}") String secret,
        @Value("${petclinic.auth.token-ttl-minutes:480}") long ttlMinutes) {
        return new TokenService(secret, Duration.ofMinutes(ttlMinutes));
    }

    @Bean
    PasswordHasher passwordHasher() {
        return new PasswordHasher();
    }

    @Bean
    FilterRegistrationBean<VetsAuthFilter> vetsAuthFilter(TokenService tokenService) {
        FilterRegistrationBean<VetsAuthFilter> registration = new FilterRegistrationBean<>(new VetsAuthFilter(tokenService));
        registration.addUrlPatterns("/*");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
        return registration;
    }
}

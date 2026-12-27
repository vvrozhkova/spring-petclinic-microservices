package org.springframework.samples.petclinic.customers.security;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.samples.petclinic.auth.TokenService;

@Configuration
public class CustomersSecurityConfig {

    @Bean
    TokenService tokenService(
        @Value("${petclinic.auth.jwt-secret}") String secret,
        @Value("${petclinic.auth.token-ttl-minutes:480}") long ttlMinutes) {
        return new TokenService(secret, Duration.ofMinutes(ttlMinutes));
    }

    @Bean
    FilterRegistrationBean<CustomersAuthFilter> customersAuthFilter(TokenService tokenService) {
        FilterRegistrationBean<CustomersAuthFilter> registration =
            new FilterRegistrationBean<>(new CustomersAuthFilter(tokenService));
        registration.addUrlPatterns("/*");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
        return registration;
    }
}

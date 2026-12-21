package org.springframework.samples.petclinic.realtime.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class RealtimePropertiesTest {

    @Test
    void shouldApplyDefaultsWhenPropertiesAreMissing() {
        RealtimeProperties properties = new RealtimeProperties(null, 0, " ");

        assertEquals("*", properties.allowedOriginPatterns());
        assertArrayEquals(new String[] { "*" }, properties.originPatterns());
        assertEquals(RealtimeProperties.DEFAULT_MAX_SUBSCRIPTIONS, properties.maxSubscriptionsPerSession());
        assertEquals(RealtimeProperties.DEFAULT_CHANNEL, properties.channel());
    }

    @Test
    void shouldSplitAllowedOriginPatterns() {
        RealtimeProperties properties = new RealtimeProperties(" http://localhost:8080, https://petclinic.example.com ", 5, "custom");

        assertArrayEquals(new String[] { "http://localhost:8080", "https://petclinic.example.com" },
            properties.originPatterns());
        assertEquals(5, properties.maxSubscriptionsPerSession());
        assertEquals("custom", properties.channel());
    }
}

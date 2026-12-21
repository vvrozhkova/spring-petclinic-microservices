package org.springframework.samples.petclinic.realtime.config;

import java.util.Arrays;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "petclinic.realtime")
public record RealtimeProperties(
    String allowedOriginPatterns,
    int maxSubscriptionsPerSession,
    String channel) {

    static final String DEFAULT_CHANNEL = "petclinic:realtime:schedule";
    static final int DEFAULT_MAX_SUBSCRIPTIONS = 10;

    public RealtimeProperties {
        allowedOriginPatterns = allowedOriginPatterns == null || allowedOriginPatterns.isBlank()
            ? "*"
            : allowedOriginPatterns;
        maxSubscriptionsPerSession = maxSubscriptionsPerSession > 0
            ? maxSubscriptionsPerSession
            : DEFAULT_MAX_SUBSCRIPTIONS;
        channel = channel == null || channel.isBlank() ? DEFAULT_CHANNEL : channel;
    }

    public String[] originPatterns() {
        return Arrays.stream(allowedOriginPatterns.split(","))
            .map(String::trim)
            .filter(pattern -> !pattern.isEmpty())
            .toArray(String[]::new);
    }
}

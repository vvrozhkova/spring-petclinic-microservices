package org.springframework.samples.petclinic.auth;

/**
 * Small helpers for extracting bearer tokens from HTTP requests.
 */
public final class BearerTokens {

    private static final String PREFIX = "Bearer ";

    private BearerTokens() {
    }

    public static String fromHeader(String authorizationHeader) {
        if (authorizationHeader == null) {
            return null;
        }
        String trimmed = authorizationHeader.trim();
        if (trimmed.length() <= PREFIX.length()
            || !trimmed.regionMatches(true, 0, PREFIX, 0, PREFIX.length())) {
            return null;
        }
        String token = trimmed.substring(PREFIX.length()).trim();
        return token.isEmpty() ? null : token;
    }
}

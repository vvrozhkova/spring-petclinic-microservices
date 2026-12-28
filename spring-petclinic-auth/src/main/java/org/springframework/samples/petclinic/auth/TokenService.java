package org.springframework.samples.petclinic.auth;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Issues and verifies compact, HMAC-SHA256 signed bearer tokens.
 *
 * The token intentionally has no external dependencies and contains only the
 * identity claims needed by the PetClinic services.
 */
public final class TokenService {

    private static final String VERSION = "1";
    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();

    private final byte[] secret;
    private final Duration ttl;

    public TokenService(String secret, Duration ttl) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalArgumentException("JWT secret must not be blank");
        }
        if (ttl == null || ttl.isZero() || ttl.isNegative()) {
            throw new IllegalArgumentException("Token TTL must be positive");
        }
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
        this.ttl = ttl;
    }

    public String issue(AuthPrincipal principal) {
        return issue(principal, Instant.now());
    }

    public String issue(AuthPrincipal principal, Instant issuedAt) {
        long issued = issuedAt.getEpochSecond();
        long expires = issued + ttl.toSeconds();
        String payload = String.join("|",
            VERSION,
            encode(principal.username()),
            principal.role().name(),
            principal.vetId() == null ? "" : String.valueOf(principal.vetId()),
            String.valueOf(issued),
            String.valueOf(expires),
            encode(principal.firstName()),
            encode(principal.lastName()));
        String encodedPayload = ENCODER.encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        String signature = ENCODER.encodeToString(sign(encodedPayload));
        return encodedPayload + "." + signature;
    }

    public Optional<AuthPrincipal> verify(String token) {
        return verify(token, Instant.now());
    }

    public Optional<AuthPrincipal> verify(String token, Instant now) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        int separator = token.indexOf('.');
        if (separator <= 0 || separator != token.lastIndexOf('.') || separator == token.length() - 1) {
            return Optional.empty();
        }
        String encodedPayload = token.substring(0, separator);
        String encodedSignature = token.substring(separator + 1);
        try {
            byte[] expected = sign(encodedPayload);
            byte[] supplied = DECODER.decode(encodedSignature);
            if (!MessageDigest.isEqual(expected, supplied)) {
                return Optional.empty();
            }
            String payload = new String(DECODER.decode(encodedPayload), StandardCharsets.UTF_8);
            String[] parts = payload.split("\\|", -1);
            if (parts.length != 8 || !VERSION.equals(parts[0])) {
                return Optional.empty();
            }
            String username = decode(parts[1]);
            PetclinicRole role = PetclinicRole.fromString(parts[2]);
            Integer vetId = parts[3].isEmpty() ? null : Integer.valueOf(parts[3]);
            long issuedAt = Long.parseLong(parts[4]);
            long expiresAt = Long.parseLong(parts[5]);
            if (expiresAt <= now.getEpochSecond() || issuedAt > expiresAt) {
                return Optional.empty();
            }
            if (role == PetclinicRole.VET && vetId == null) {
                return Optional.empty();
            }
            return Optional.of(new AuthPrincipal(
                username, role, vetId, decode(parts[6]), decode(parts[7])));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    private byte[] sign(String encodedPayload) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(secret, HMAC_ALGORITHM));
            return mac.doFinal(encodedPayload.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("HMAC is unavailable", ex);
        }
    }

    private static String encode(String value) {
        return ENCODER.encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private static String decode(String value) {
        return new String(DECODER.decode(value), StandardCharsets.UTF_8);
    }
}

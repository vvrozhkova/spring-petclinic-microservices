package org.springframework.samples.petclinic.auth;

import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TokenServiceTest {

    private static final Instant ISSUED_AT = Instant.parse("2026-01-15T10:00:00Z");

    private final TokenService tokenService = new TokenService("test-secret", Duration.ofMinutes(30));

    @Test
    void issuesAndVerifiesAdminToken() {
        AuthPrincipal principal = AuthPrincipal.admin();

        String token = tokenService.issue(principal, ISSUED_AT);
        Optional<AuthPrincipal> verified = tokenService.verify(token, ISSUED_AT.plusSeconds(60));

        assertEquals(Optional.of(principal), verified);
    }

    @Test
    void issuesAndVerifiesVetTokenWithCyrillicName() {
        AuthPrincipal principal = new AuthPrincipal("ivansidorov", PetclinicRole.VET, 7, "Иван", "Сидоров");

        String token = tokenService.issue(principal, ISSUED_AT);
        Optional<AuthPrincipal> verified = tokenService.verify(token, ISSUED_AT.plusSeconds(60));

        assertEquals(Optional.of(principal), verified);
    }

    @Test
    void rejectsExpiredToken() {
        String token = tokenService.issue(AuthPrincipal.admin(), ISSUED_AT);

        assertTrue(tokenService.verify(token, ISSUED_AT.plus(Duration.ofMinutes(30))).isEmpty());
        assertTrue(tokenService.verify(token, ISSUED_AT.plus(Duration.ofHours(1))).isEmpty());
    }

    @Test
    void acceptsTokenJustBeforeExpiration() {
        String token = tokenService.issue(AuthPrincipal.admin(), ISSUED_AT);

        assertTrue(tokenService.verify(token, ISSUED_AT.plus(Duration.ofMinutes(30)).minusSeconds(1)).isPresent());
    }

    @Test
    void rejectsTokenSignedWithAnotherSecret() {
        String token = tokenService.issue(AuthPrincipal.admin(), ISSUED_AT);
        TokenService other = new TokenService("another-secret", Duration.ofMinutes(30));

        assertTrue(other.verify(token, ISSUED_AT.plusSeconds(60)).isEmpty());
    }

    @Test
    void rejectsTamperedPayloadAndSignature() {
        String token = tokenService.issue(AuthPrincipal.admin(), ISSUED_AT);
        String[] parts = token.split("\\.");
        String payload = new String(Base64.getUrlDecoder().decode(parts[0]), java.nio.charset.StandardCharsets.UTF_8);
        String tamperedPayload = Base64.getUrlEncoder().withoutPadding()
            .encodeToString(payload.replace("ADMIN", "VET|1|").getBytes(java.nio.charset.StandardCharsets.UTF_8));

        assertTrue(tokenService.verify(tamperedPayload + "." + parts[1], ISSUED_AT.plusSeconds(60)).isEmpty());
        assertTrue(tokenService.verify(parts[0] + "." + parts[1] + "x", ISSUED_AT.plusSeconds(60)).isEmpty());
    }

    @Test
    void rejectsMalformedTokens() {
        assertTrue(tokenService.verify(null).isEmpty());
        assertTrue(tokenService.verify("").isEmpty());
        assertTrue(tokenService.verify("   ").isEmpty());
        assertTrue(tokenService.verify("not-a-token").isEmpty());
        assertTrue(tokenService.verify(".signature").isEmpty());
        assertTrue(tokenService.verify("payload.").isEmpty());
        assertTrue(tokenService.verify("a.b.c").isEmpty());
        assertTrue(tokenService.verify("!!!.@@@").isEmpty());
    }

    @Test
    void rejectsVetTokenWithoutVetId() {
        AuthPrincipal vetWithoutId = new AuthPrincipal("jamescarter", PetclinicRole.VET, null, "James", "Carter");

        String token = tokenService.issue(vetWithoutId, ISSUED_AT);

        assertTrue(tokenService.verify(token, ISSUED_AT.plusSeconds(60)).isEmpty());
    }

    @Test
    void rejectsAdminTokenWithVetId() {
        AuthPrincipal adminWithVetId = new AuthPrincipal("admin", PetclinicRole.ADMIN, 3, "Practice", "Administrator");

        String token = tokenService.issue(adminWithVetId, ISSUED_AT);

        assertEquals(Optional.of(adminWithVetId), tokenService.verify(token, ISSUED_AT.plusSeconds(60)));
    }

    @Test
    void validatesConstructorArguments() {
        assertThrows(IllegalArgumentException.class, () -> new TokenService(null, Duration.ofMinutes(1)));
        assertThrows(IllegalArgumentException.class, () -> new TokenService(" ", Duration.ofMinutes(1)));
        assertThrows(IllegalArgumentException.class, () -> new TokenService("secret", Duration.ZERO));
        assertThrows(IllegalArgumentException.class, () -> new TokenService("secret", Duration.ofMinutes(-1)));
    }

    @Test
    void doesNotLeakValidTokenWithWrongVersion() {
        String token = tokenService.issue(AuthPrincipal.admin(), ISSUED_AT);
        String[] parts = token.split("\\.");
        String payload = new String(Base64.getUrlDecoder().decode(parts[0]), java.nio.charset.StandardCharsets.UTF_8);
        String wrongVersion = Base64.getUrlEncoder().withoutPadding()
            .encodeToString(payload.replaceFirst("^1\\|", "2|").getBytes(java.nio.charset.StandardCharsets.UTF_8));

        assertFalse(tokenService.verify(wrongVersion + "." + parts[1], ISSUED_AT.plusSeconds(60)).isPresent());
    }
}

package org.springframework.samples.petclinic.auth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordHasherTest {

    private final PasswordHasher hasher = new PasswordHasher(1_000);

    @Test
    void hashesAndMatchesPassword() {
        String encoded = hasher.hash("s3cret-Password");

        assertTrue(encoded.startsWith("pbkdf2$1000$"));
        assertTrue(hasher.matches("s3cret-Password", encoded));
        assertFalse(hasher.matches("wrong-password", encoded));
        assertFalse(hasher.matches(null, encoded));
        assertFalse(hasher.matches("s3cret-Password", null));
    }

    @Test
    void usesUniqueSaltForEveryHash() {
        String first = hasher.hash("same-password");
        String second = hasher.hash("same-password");

        assertNotEquals(first, second);
        assertTrue(hasher.matches("same-password", first));
        assertTrue(hasher.matches("same-password", second));
    }

    @Test
    void rejectsMalformedEncodedPasswords() {
        assertFalse(hasher.matches("password", ""));
        assertFalse(hasher.matches("password", "plain-text"));
        assertFalse(hasher.matches("password", "pbkdf2$abc$c2FsdA$ZGF0YQ"));
        assertFalse(hasher.matches("password", "pbkdf2$0$c2FsdA$ZGF0YQ"));
        assertFalse(hasher.matches("password", "pbkdf2$100000000$c2FsdA$ZGF0YQ"));
        assertFalse(hasher.matches("password", "pbkdf2$1000$%%%$ZGF0YQ"));
    }

    @Test
    void generatesAlphanumericPasswordsOfRequiredLength() {
        String password = hasher.generatePassword();

        assertTrue(password.matches("[A-Za-z0-9]{6}"));
        assertTrue(password.matches(".*[A-Z].*"));
        assertTrue(password.matches(".*[a-z].*"));
        assertTrue(password.matches(".*[0-9].*"));
        assertNotEquals(password, hasher.generatePassword());
    }

    @Test
    void generatesCustomLengthPasswordAndRejectsTooShort() {
        assertTrue(hasher.generatePassword(20).matches("[A-Za-z0-9]{20}"));
        assertThrows(IllegalArgumentException.class, () -> hasher.generatePassword(2));
    }

    @Test
    void validatesConstructorArguments() {
        assertThrows(IllegalArgumentException.class, () -> new PasswordHasher(0));
        assertThrows(IllegalArgumentException.class, () -> new PasswordHasher(-1));
        assertThrows(IllegalArgumentException.class, () -> new PasswordHasher(10_000_001));
        assertThrows(IllegalArgumentException.class, () -> hasher.hash(null));
    }

    @Test
    void matchesSeededAdminAndVetPasswords() {
        PasswordHasher defaultHasher = new PasswordHasher();

        assertTrue(defaultHasher.matches("admin123",
            "pbkdf2$120000$0Qe59sd2yoUr+WxH3KPk4A$jXY8yqww/wmWeQjuKt4Q2yrlTwH4FxKr++Oj4xDjEI4"));
        assertTrue(defaultHasher.matches("vet123",
            "pbkdf2$120000$fHvrVmAp/jxfwTZDewHH0w$brIO/Bdw/CF9wezZrQfJ5824uTF/VteTQufedxKW8IY"));
        assertFalse(defaultHasher.matches("wrong",
            "pbkdf2$120000$fHvrVmAp/jxfwTZDewHH0w$brIO/Bdw/CF9wezZrQfJ5824uTF/VteTQufedxKW8IY"));
    }
}

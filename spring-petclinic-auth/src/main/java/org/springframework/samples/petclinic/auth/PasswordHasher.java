package org.springframework.samples.petclinic.auth;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * PBKDF2-HMAC-SHA256 password hashing and random password generation.
 */
public final class PasswordHasher {

    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final String PREFIX = "pbkdf2";
    private static final int SALT_BYTES = 16;
    private static final int KEY_BITS = 256;
    private static final int MAX_ITERATIONS = 10_000_000;
    private static final String PASSWORD_LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
    private static final String PASSWORD_DIGITS = "0123456789";
    private static final String PASSWORD_ALPHABET = PASSWORD_LETTERS + PASSWORD_DIGITS;
    private static final Base64.Encoder ENCODER = Base64.getEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getDecoder();

    private final SecureRandom random = new SecureRandom();
    private final int iterations;

    public PasswordHasher() {
        this((int) AuthDefaults.PASSWORD_ITERATIONS);
    }

    public PasswordHasher(int iterations) {
        if (iterations <= 0 || iterations > MAX_ITERATIONS) {
            throw new IllegalArgumentException("Invalid PBKDF2 iteration count");
        }
        this.iterations = iterations;
    }

    public String hash(String rawPassword) {
        if (rawPassword == null) {
            throw new IllegalArgumentException("Password is required");
        }
        byte[] salt = new byte[SALT_BYTES];
        random.nextBytes(salt);
        byte[] derived = derive(rawPassword, salt, iterations);
        return PREFIX + "$" + iterations + "$" + ENCODER.encodeToString(salt) + "$" + ENCODER.encodeToString(derived);
    }

    public boolean matches(String rawPassword, String encodedPassword) {
        if (rawPassword == null || encodedPassword == null) {
            return false;
        }
        String[] parts = encodedPassword.split("\\$");
        if (parts.length != 4 || !PREFIX.equals(parts[0])) {
            return false;
        }
        try {
            int storedIterations = Integer.parseInt(parts[1]);
            if (storedIterations <= 0 || storedIterations > MAX_ITERATIONS) {
                return false;
            }
            byte[] salt = DECODER.decode(parts[2]);
            byte[] expected = DECODER.decode(parts[3]);
            byte[] actual = derive(rawPassword, salt, storedIterations);
            return MessageDigest.isEqual(expected, actual);
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    public String generatePassword() {
        return generatePassword(AuthDefaults.PASSWORD_LENGTH);
    }

    public String generatePassword(int length) {
        if (length < 3) {
            throw new IllegalArgumentException("Generated password must contain letters and digits");
        }
        char[] characters = new char[length];
        characters[0] = randomChar(PASSWORD_LETTERS.toUpperCase(java.util.Locale.ROOT));
        characters[1] = randomChar(PASSWORD_LETTERS.toLowerCase(java.util.Locale.ROOT));
        characters[2] = randomChar(PASSWORD_DIGITS);
        for (int i = 3; i < length; i++) {
            characters[i] = randomChar(PASSWORD_ALPHABET);
        }
        for (int i = length - 1; i > 0; i--) {
            int swapIndex = random.nextInt(i + 1);
            char temp = characters[i];
            characters[i] = characters[swapIndex];
            characters[swapIndex] = temp;
        }
        return new String(characters);
    }

    private char randomChar(String alphabet) {
        return alphabet.charAt(random.nextInt(alphabet.length()));
    }

    private static byte[] derive(String rawPassword, byte[] salt, int iterations) {
        PBEKeySpec spec = new PBEKeySpec(rawPassword.toCharArray(), salt, iterations, KEY_BITS);
        try {
            return SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("PBKDF2 is unavailable", ex);
        } finally {
            spec.clearPassword();
        }
    }

    static String base64(byte[] value) {
        return ENCODER.encodeToString(value);
    }

    static byte[] utf8(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }
}

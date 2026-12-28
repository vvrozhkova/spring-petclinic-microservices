package org.springframework.samples.petclinic.auth;

/**
 * Defaults shared by the services that issue and verify authentication tokens.
 */
public final class AuthDefaults {

    public static final String JWT_SECRET =
        "petclinic-change-me-jwt-secret-please-set-PETCLINIC_JWT_SECRET-2026";

    public static final long TOKEN_TTL_MINUTES = 480;

    public static final long PASSWORD_ITERATIONS = 120_000;

    public static final int PASSWORD_LENGTH = 6;

    public static final String PRINCIPAL_ATTRIBUTE = "petclinic.auth.principal";

    private AuthDefaults() {
    }
}

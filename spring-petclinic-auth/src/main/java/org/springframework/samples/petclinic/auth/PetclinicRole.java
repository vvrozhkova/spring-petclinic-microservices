package org.springframework.samples.petclinic.auth;

public enum PetclinicRole {
    ADMIN,
    VET;

    public static PetclinicRole fromString(String value) {
        if (value == null) {
            throw new IllegalArgumentException("Role is required");
        }
        return PetclinicRole.valueOf(value.trim().toUpperCase(java.util.Locale.ROOT));
    }
}

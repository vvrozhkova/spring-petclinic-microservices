package org.springframework.samples.petclinic.auth;

/**
 * Authenticated user identity extracted from a verified bearer token.
 */
public record AuthPrincipal(
    String username,
    PetclinicRole role,
    Integer vetId,
    String firstName,
    String lastName) {

    public AuthPrincipal {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Username is required");
        }
        if (role == null) {
            throw new IllegalArgumentException("Role is required");
        }
        if (firstName == null) {
            firstName = "";
        }
        if (lastName == null) {
            lastName = "";
        }
    }

    public static AuthPrincipal admin() {
        return new AuthPrincipal("admin", PetclinicRole.ADMIN, null, "Practice", "Administrator");
    }

    public static AuthPrincipal system() {
        return admin();
    }

    public boolean isAdmin() {
        return role == PetclinicRole.ADMIN;
    }

    public boolean isVet() {
        return role == PetclinicRole.VET;
    }

    public boolean ownsVet(Integer otherVetId) {
        return role == PetclinicRole.ADMIN
            || (vetId != null && otherVetId != null && vetId.equals(otherVetId));
    }
}

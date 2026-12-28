package org.springframework.samples.petclinic.vets.web;

import org.springframework.samples.petclinic.auth.PetclinicRole;

public record LoginResponse(
    String token,
    String username,
    PetclinicRole role,
    Integer vetId,
    String firstName,
    String lastName) {
}

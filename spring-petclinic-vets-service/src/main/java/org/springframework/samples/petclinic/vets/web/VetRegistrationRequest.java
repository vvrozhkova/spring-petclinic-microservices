package org.springframework.samples.petclinic.vets.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record VetRegistrationRequest(
    @NotBlank @Size(max = 30) String firstName,
    @NotBlank @Size(max = 30) String lastName,
    java.util.List<Integer> specialtyIds) {
}

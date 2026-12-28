package org.springframework.samples.petclinic.vets.web;

import java.util.List;

import org.springframework.samples.petclinic.vets.model.Specialty;

public record VetRegistrationResponse(
    Integer id,
    String firstName,
    String lastName,
    String username,
    String password,
    List<Specialty> specialties) {
}

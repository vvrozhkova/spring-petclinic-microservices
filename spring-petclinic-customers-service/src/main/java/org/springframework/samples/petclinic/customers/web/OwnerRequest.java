package org.springframework.samples.petclinic.customers.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Owner details used to create or update an owner")
public record OwnerRequest(
    @Schema(description = "Owner's first name", example = "George")
    @NotBlank String firstName,
    @Schema(description = "Owner's last name", example = "Franklin")
    @NotBlank String lastName,
    @Schema(description = "Street address", example = "110 W. Liberty St.")
    @NotBlank String address,
    @Schema(description = "City", example = "Madison")
    @NotBlank String city,
    @Schema(description = "Telephone number: up to 12 digits, no fractional part", example = "6085551023")
    @NotBlank
    @Digits(fraction = 0, integer = 12)
    String telephone
) {
}

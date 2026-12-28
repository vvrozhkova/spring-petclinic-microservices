package org.springframework.samples.petclinic.vets.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Запрос на регистрацию нового ветеринара (только для роли ADMIN)")
public record VetRegistrationRequest(
    @Schema(description = "Имя ветеринара (до 30 символов)", example = "Anna")
    @NotBlank @Size(max = 30) String firstName,
    @Schema(description = "Фамилия ветеринара (до 30 символов)", example = "Petrova")
    @NotBlank @Size(max = 30) String lastName,
    @Schema(description = "Необязательные идентификаторы специализаций из справочника /specialties; неизвестные id игнорируются", example = "[1, 2]")
    java.util.List<Integer> specialtyIds) {
}

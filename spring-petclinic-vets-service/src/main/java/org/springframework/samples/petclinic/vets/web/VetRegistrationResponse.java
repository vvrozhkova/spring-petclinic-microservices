package org.springframework.samples.petclinic.vets.web;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.samples.petclinic.vets.model.Specialty;

@Schema(description = "Созданный ветеринар и сгенерированные учётные данные (логин и пароль показываются один раз)")
public record VetRegistrationResponse(
    @Schema(description = "Идентификатор созданного ветеринара", example = "7")
    Integer id,
    @Schema(description = "Имя", example = "Anna")
    String firstName,
    @Schema(description = "Фамилия", example = "Petrova")
    String lastName,
    @Schema(description = "Сгенерированный уникальный логин из транслитерации имени и фамилии", example = "annapetrova")
    String username,
    @Schema(description = "Сгенерированный случайный пароль из 6 символов [A-Za-z0-9]; сохраните его, повторно он не показывается", example = "aB3xY9")
    String password,
    @Schema(description = "Специализации ветеринара")
    List<Specialty> specialties) {
}

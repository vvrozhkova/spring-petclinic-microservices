package org.springframework.samples.petclinic.vets.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Учётные данные для входа ветеринара или администратора")
public record LoginRequest(
    @Schema(description = "Логин (нечувствителен к регистру и пробелам по краям); например, admin или jamescarter", example = "admin")
    @NotBlank @Size(max = 80) String username,
    @Schema(description = "Пароль", example = "admin123")
    @NotBlank @Size(max = 200) String password) {
}

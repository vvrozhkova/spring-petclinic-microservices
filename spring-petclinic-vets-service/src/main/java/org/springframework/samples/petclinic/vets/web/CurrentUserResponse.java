package org.springframework.samples.petclinic.vets.web;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.samples.petclinic.auth.PetclinicRole;

@Schema(description = "Данные текущего пользователя из bearer-токена")
public record CurrentUserResponse(
    @Schema(description = "Логин пользователя", example = "jamescarter")
    String username,
    @Schema(description = "Роль: ADMIN или VET", example = "VET")
    PetclinicRole role,
    @Schema(description = "Идентификатор ветеринара (только для роли VET; для ADMIN — null)", example = "1")
    Integer vetId,
    @Schema(description = "Имя", example = "James")
    String firstName,
    @Schema(description = "Фамилия", example = "Carter")
    String lastName) {
}

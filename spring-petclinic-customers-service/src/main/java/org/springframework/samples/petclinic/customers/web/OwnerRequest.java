package org.springframework.samples.petclinic.customers.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Данные владельца для создания или обновления")
public record OwnerRequest(
    @Schema(description = "Имя владельца", example = "George")
    @NotBlank String firstName,
    @Schema(description = "Фамилия владельца", example = "Franklin")
    @NotBlank String lastName,
    @Schema(description = "Адрес улицы", example = "110 W. Liberty St.")
    @NotBlank String address,
    @Schema(description = "Город", example = "Madison")
    @NotBlank String city,
    @Schema(description = "Номер телефона: до 12 цифр, без дробной части", example = "6085551023")
    @NotBlank
    @Digits(fraction = 0, integer = 12)
    String telephone
) {
}

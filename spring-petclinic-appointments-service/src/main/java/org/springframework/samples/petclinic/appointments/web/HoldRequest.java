package org.springframework.samples.petclinic.appointments.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

@Schema(description = "Запрос на временную бронь слота записи")
public record HoldRequest(
    @Schema(description = "Идентификатор ветеринара", example = "1")
    @Min(1) int vetId,
    @Schema(description = "Идентификатор владельца", example = "1")
    @Min(1) int ownerId,
    @Schema(description = "Идентификатор питомца", example = "1")
    @Min(1) int petId,
    @Schema(description = "Дата записи в формате yyyy-MM-dd", example = "2026-12-21")
    @NotNull LocalDate date,
    @Schema(description = "Время записи в формате HH:mm (24 часа)", example = "10:30")
    @NotNull @Pattern(regexp = "^([01]\\d|2[0-3]):[0-5]\\d$") String time,
    @Schema(description = "Необязательное отображаемое имя ветеринара (до 255 символов)", example = "James Carter")
    @Size(max = 255) String vetName,
    @Schema(description = "Необязательное отображаемое имя питомца (до 255 символов)", example = "Leo")
    @Size(max = 255) String petName,
    @Schema(description = "Необязательное отображаемое имя владельца (до 255 символов)", example = "George Franklin")
    @Size(max = 255) String ownerName,
    @Schema(description = "Необязательное отображаемое название типа питомца (до 255 символов)", example = "cat")
    @Size(max = 255) String petType) {
}

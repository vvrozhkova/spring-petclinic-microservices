package org.springframework.samples.petclinic.appointments.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Запрос на подтверждение брони слота и создание записи")
public record BookAppointmentRequest(
    @Schema(description = "Идентификатор брони, возвращённый POST /appointments/holds", example = "3f1c2a9e-7b8d-4f0a-9c1e-2d3b4a5c6d7e")
    @NotBlank String holdId,
    @Schema(description = "Необязательное описание записи (до 500 символов)", example = "Ежегодная вакцинация")
    @Size(max = 500) String description) {
}

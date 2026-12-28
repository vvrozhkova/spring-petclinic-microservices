package org.springframework.samples.petclinic.vets.web;

import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.samples.petclinic.vets.model.Specialty;
import org.springframework.samples.petclinic.vets.service.VetService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/specialties")
@Tag(name = "Специализации", description = "Справочник специализаций ветеринаров")
class SpecialtyResource {

    private final VetService vetService;

    SpecialtyResource(VetService vetService) {
        this.vetService = vetService;
    }

    @GetMapping
    @Operation(summary = "Список специализаций",
        description = "Возвращает справочник специализаций ветеринаров. Доступно любому аутентифицированному пользователю (`ADMIN` или `VET`).")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Список специализаций возвращён",
            content = @Content(mediaType = "application/json",
                array = @ArraySchema(schema = @Schema(implementation = Specialty.class)))),
        @ApiResponse(responseCode = "401", description = "Токен отсутствует, недействителен или просрочен")
    })
    public List<Specialty> listSpecialties() {
        return vetService.findAllSpecialties();
    }
}

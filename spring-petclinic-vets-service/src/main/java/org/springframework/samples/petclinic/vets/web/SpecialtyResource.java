package org.springframework.samples.petclinic.vets.web;

import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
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
    @Operation(summary = "Список специализаций")
    public List<Specialty> listSpecialties() {
        return vetService.findAllSpecialties();
    }
}

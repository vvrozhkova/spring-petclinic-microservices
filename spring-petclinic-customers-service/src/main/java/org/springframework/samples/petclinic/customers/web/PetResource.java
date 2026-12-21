/*
 * Copyright 2002-2021 the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.springframework.samples.petclinic.customers.web;

import io.micrometer.core.annotation.Timed;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.samples.petclinic.customers.model.Pet;
import org.springframework.samples.petclinic.customers.model.PetType;
import org.springframework.samples.petclinic.customers.service.PetService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * @author Juergen Hoeller
 * @author Ken Krebs
 * @author Arjen Poutsma
 * @author Maciej Szarlinski
 * @author Ramazan Sakin
 */
@RestController
@Timed("petclinic.pet")
@Tag(name = "Pets", description = "Manage owners' pets and reference pet types")
class PetResource {

    private static final Logger log = LoggerFactory.getLogger(PetResource.class);

    private final PetService petService;

    PetResource(PetService petService) {
        this.petService = petService;
    }

    @GetMapping("/petTypes")
    @Operation(summary = "List pet types",
        description = "Returns all reference pet types (for example cat, dog, hamster).")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Pet types returned",
            content = @Content(mediaType = "application/json",
                array = @ArraySchema(schema = @Schema(implementation = PetType.class))))
    })
    public List<PetType> getPetTypes() {
        log.info("[request from api-gateway to customers-service] GET /petTypes: listing pet types");
        List<PetType> petTypes = petService.getPetTypes();
        log.info("[response from customers-service to api-gateway] GET /petTypes: pet types listed {}", petTypes);
        return petTypes;
    }

    @PostMapping("/owners/{ownerId}/pets")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a pet to an owner",
        description = "Creates a pet for the given owner and emits a `PetCreated` event to Kafka topic `petclinic.pets`. "
            + "`typeId` is resolved against the pet types catalog; if no matching pet type exists, the saved pet has a null type.")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Pet created",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = Pet.class))),
        @ApiResponse(responseCode = "400", description = "Request body or ownerId is invalid"),
        @ApiResponse(responseCode = "404", description = "Owner not found")
    })
    public Pet processCreationForm(
        @Valid @RequestBody PetRequest petRequest,
        @Parameter(description = "Owner identifier", example = "1")
        @PathVariable("ownerId") @Min(1) int ownerId) {

        log.info("[request from api-gateway to customers-service] POST /owners/{}/pets: creating pet {}", ownerId, petRequest);
        Pet saved = petService.addPet(ownerId, petRequest);
        log.info("[response from customers-service to api-gateway] POST /owners/{}/pets: pet created {}", ownerId, saved);
        return saved;
    }

    @PutMapping("/owners/{ownerId}/pets/{petId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Update a pet",
        description = "Replaces a pet's name, birth date and type. The pet is looked up by `petId`; `ownerId` is accepted in the path but not used for the lookup. Returns 404 if the pet does not exist.")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Pet updated"),
        @ApiResponse(responseCode = "400", description = "Request body or petId is invalid"),
        @ApiResponse(responseCode = "404", description = "Pet not found")
    })
    public void processUpdateForm(
        @Valid @RequestBody PetRequest petRequest,
        @Parameter(description = "Pet identifier", example = "1")
        @PathVariable("petId") @Min(1) int petId,
        @Parameter(description = "Owner identifier from the path; not used by this operation", example = "1")
        @PathVariable("ownerId") int ownerId) {
        log.info("[request from api-gateway to customers-service] PUT /owners/*/pets/{}: updating pet {}", petId, petRequest);
        petService.updatePet(petId, petRequest);
        log.info("[response from customers-service to api-gateway] PUT /owners/*/pets/{}: pet updated (204 No Content)", petId);
    }

    @GetMapping("owners/{ownerId}/pets/{petId}")
    @Operation(summary = "Get pet details",
        description = "Returns pet details including the owner's full name and pet type. The pet is looked up by `petId`; `ownerId` is accepted in the path but not used for the lookup.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Pet details returned",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = PetDetails.class))),
        @ApiResponse(responseCode = "404", description = "Pet not found")
    })
    public PetDetails findPet(
        @Parameter(description = "Owner identifier from the path; not used by this operation", example = "1")
        @PathVariable("ownerId") int ownerId,
        @Parameter(description = "Pet identifier", example = "1")
        @PathVariable("petId") int petId) {
        log.info("[request from api-gateway to customers-service] GET /owners/*/pets/{}: finding pet", petId);
        Pet pet = petService.findPetById(petId);
        PetDetails details = new PetDetails(pet);
        log.info("[response from customers-service to api-gateway] GET /owners/*/pets/{}: pet found {}", petId, details);
        return details;
    }
}

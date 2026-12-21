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
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.samples.petclinic.customers.model.*;
import org.springframework.samples.petclinic.customers.outbox.EventTopics;
import org.springframework.samples.petclinic.customers.outbox.OutboxService;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * @author Juergen Hoeller
 * @author Ken Krebs
 * @author Arjen Poutsma
 * @author Maciej Szarlinski
 * @author Ramazan Sakin
 */
@RestController
@Timed("petclinic.pet")
class PetResource {

    private static final Logger log = LoggerFactory.getLogger(PetResource.class);

    private final PetRepository petRepository;
    private final OwnerRepository ownerRepository;
    private final OutboxService outboxService;

    PetResource(PetRepository petRepository, OwnerRepository ownerRepository, OutboxService outboxService) {
        this.petRepository = petRepository;
        this.ownerRepository = ownerRepository;
        this.outboxService = outboxService;
    }

    @GetMapping("/petTypes")
    public List<PetType> getPetTypes() {
        log.info("[request from api-gateway to customers-service] GET /petTypes: listing pet types");
        List<PetType> petTypes = petRepository.findPetTypes();
        log.info("[response from customers-service to api-gateway] GET /petTypes: pet types listed {}", petTypes);
        return petTypes;
    }

    @PostMapping("/owners/{ownerId}/pets")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Pet processCreationForm(
        @RequestBody @Valid PetRequest petRequest,
        @PathVariable("ownerId") @Min(1) int ownerId) {

        log.info("[request from api-gateway to customers-service] POST /owners/{}/pets: creating pet {}", ownerId, petRequest);
        Owner owner = ownerRepository.findById(ownerId)
            .orElseThrow(() -> new ResourceNotFoundException("Owner " + ownerId + " not found"));

        final Pet pet = new Pet();
        pet.setOwner(owner);
        Pet saved = save(pet, petRequest);
        owner.addPet(saved);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("petId", saved.getId());
        data.put("ownerId", ownerId);
        data.put("ownerFirstName", owner.getFirstName());
        data.put("ownerLastName", owner.getLastName());
        data.put("name", saved.getName());
        data.put("birthDate", saved.getBirthDate() == null ? null
            : saved.getBirthDate().toInstant().atZone(ZoneId.systemDefault()).toLocalDate().toString());
        outboxService.enqueue(EventTopics.PETS, "Pet", String.valueOf(saved.getId()), "PetCreated", data);
        log.info("[database] Saved pet; [kafka:{}] queued PetCreated event: {}", EventTopics.PETS, saved);
        log.info("[response from customers-service to api-gateway] POST /owners/{}/pets: pet created {}", ownerId, saved);
        return saved;
    }

    @PutMapping("/owners/*/pets/{petId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void processUpdateForm(@Valid @RequestBody PetRequest petRequest,
                                  @PathVariable("petId") @Min(1) int petId) {
        log.info("[request from api-gateway to customers-service] PUT /owners/*/pets/{}: updating pet {}", petId, petRequest);
        Pet pet = findPetById(petId);
        Pet saved = save(pet, petRequest);
        log.info("[database] Saved pet: {}", saved);
        log.info("[response from customers-service to api-gateway] PUT /owners/*/pets/{}: pet updated (204 No Content)", petId);
    }

    private Pet save(final Pet pet, final PetRequest petRequest) {

        pet.setName(petRequest.name());
        pet.setBirthDate(petRequest.birthDate());

        petRepository.findPetTypeById(petRequest.typeId())
            .ifPresent(pet::setType);

        return petRepository.save(pet);
    }

    @GetMapping("owners/*/pets/{petId}")
    public PetDetails findPet(@PathVariable("petId") int petId) {
        log.info("[request from api-gateway to customers-service] GET /owners/*/pets/{}: finding pet", petId);
        Pet pet = findPetById(petId);
        PetDetails details = new PetDetails(pet);
        log.info("[response from customers-service to api-gateway] GET /owners/*/pets/{}: pet found {}", petId, details);
        return details;
    }


    private Pet findPetById(int petId) {
        return petRepository.findById(petId)
            .orElseThrow(() -> new ResourceNotFoundException("Pet " + petId + " not found"));
    }

}

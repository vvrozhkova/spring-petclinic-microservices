package org.springframework.samples.petclinic.customers.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.samples.petclinic.customers.model.Owner;
import org.springframework.samples.petclinic.customers.model.OwnerRepository;
import org.springframework.samples.petclinic.customers.model.Pet;
import org.springframework.samples.petclinic.customers.model.PetRepository;
import org.springframework.samples.petclinic.customers.model.PetType;
import org.springframework.samples.petclinic.customers.outbox.EventTopics;
import org.springframework.samples.petclinic.customers.outbox.OutboxService;
import org.springframework.samples.petclinic.customers.web.PetRequest;
import org.springframework.samples.petclinic.customers.web.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class PetService {

    private static final Logger log = LoggerFactory.getLogger(PetService.class);

    private final PetRepository petRepository;
    private final OwnerRepository ownerRepository;
    private final OutboxService outboxService;

    public PetService(PetRepository petRepository, OwnerRepository ownerRepository, OutboxService outboxService) {
        this.petRepository = petRepository;
        this.ownerRepository = ownerRepository;
        this.outboxService = outboxService;
    }

    public List<PetType> getPetTypes() {
        return petRepository.findPetTypes();
    }

    @Transactional
    public Pet addPet(int ownerId, PetRequest petRequest) {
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
        data.put("birthDate", saved.getBirthDate() == null ? null : formatDate(saved.getBirthDate()));
        outboxService.enqueue(EventTopics.PETS, "Pet", String.valueOf(saved.getId()), "PetCreated", data);
        log.info("[database] Saved pet; [kafka:{}] queued PetCreated event: {}", EventTopics.PETS, saved);
        return saved;
    }

    public void updatePet(int petId, PetRequest petRequest) {
        Pet pet = findPetById(petId);
        Pet saved = save(pet, petRequest);
        log.info("[database] Saved pet: {}", saved);
    }

    public Pet findPetById(int petId) {
        return petRepository.findById(petId)
            .orElseThrow(() -> new ResourceNotFoundException("Pet " + petId + " not found"));
    }

    private static String formatDate(java.util.Date date) {
        if (date instanceof java.sql.Date sqlDate) {
            return sqlDate.toLocalDate().toString();
        }
        return date.toInstant().atZone(ZoneId.systemDefault()).toLocalDate().toString();
    }

    private Pet save(final Pet pet, final PetRequest petRequest) {
        pet.setName(petRequest.name());
        pet.setBirthDate(petRequest.birthDate());

        petRepository.findPetTypeById(petRequest.typeId())
            .ifPresent(pet::setType);

        return petRepository.save(pet);
    }
}

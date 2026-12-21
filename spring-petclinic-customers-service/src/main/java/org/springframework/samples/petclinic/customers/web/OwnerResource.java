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
import org.springframework.samples.petclinic.customers.web.mapper.OwnerEntityMapper;
import org.springframework.samples.petclinic.customers.model.Owner;
import org.springframework.samples.petclinic.customers.model.OwnerRepository;
import org.springframework.samples.petclinic.customers.outbox.EventTopics;
import org.springframework.samples.petclinic.customers.outbox.OutboxService;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * @author Juergen Hoeller
 * @author Ken Krebs
 * @author Arjen Poutsma
 * @author Michael Isvy
 * @author Maciej Szarlinski
 */
@RequestMapping("/owners")
@RestController
@Timed("petclinic.owner")
class OwnerResource {

    private static final Logger log = LoggerFactory.getLogger(OwnerResource.class);

    private final OwnerRepository ownerRepository;
    private final OwnerEntityMapper ownerEntityMapper;
    private final OutboxService outboxService;

    OwnerResource(OwnerRepository ownerRepository, OwnerEntityMapper ownerEntityMapper, OutboxService outboxService) {
        this.ownerRepository = ownerRepository;
        this.ownerEntityMapper = ownerEntityMapper;
        this.outboxService = outboxService;
    }

    /**
     * Create Owner
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Owner createOwner(@Valid @RequestBody OwnerRequest ownerRequest) {
        log.info("[request from api-gateway to customers-service] POST /owners: creating owner {}", ownerRequest);
        Owner owner = ownerEntityMapper.map(new Owner(), ownerRequest);
        Owner saved = ownerRepository.save(owner);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("ownerId", saved.getId());
        data.put("firstName", saved.getFirstName());
        data.put("lastName", saved.getLastName());
        outboxService.enqueue(EventTopics.OWNERS, "Owner", String.valueOf(saved.getId()), "OwnerCreated", data);
        log.info("[database] Saved owner; [kafka:{}] queued OwnerCreated event: {}", EventTopics.OWNERS, saved);
        log.info("[response from customers-service to api-gateway] POST /owners: owner created {}", saved);
        return saved;
    }

    /**
     * Read single Owner
     */
    @GetMapping(value = "/{ownerId}")
    public Optional<Owner> findOwner(@PathVariable("ownerId") @Min(1) int ownerId) {
        log.info("[request from api-gateway to customers-service] GET /owners/{}: finding owner", ownerId);
        Optional<Owner> owner = ownerRepository.findById(ownerId);
        if (owner.isPresent()) {
            log.info("[response from customers-service to api-gateway] GET /owners/{}: owner found {}", ownerId, owner.get());
        } else {
            log.info("[response from customers-service to api-gateway] GET /owners/{}: owner not found", ownerId);
        }
        return owner;
    }

    /**
     * Read List of Owners
     */
    @GetMapping
    public List<Owner> findAll() {
        log.info("[request from api-gateway to customers-service] GET /owners: listing owners");
        List<Owner> owners = ownerRepository.findAll();
        log.info("[response from customers-service to api-gateway] GET /owners: owners listed {}", owners);
        return owners;
    }

    /**
     * Update Owner
     */
    @PutMapping(value = "/{ownerId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateOwner(@PathVariable("ownerId") @Min(1) int ownerId, @Valid @RequestBody OwnerRequest ownerRequest) {
        log.info("[request from api-gateway to customers-service] PUT /owners/{}: updating owner {}", ownerId, ownerRequest);
        final Owner ownerModel = ownerRepository.findById(ownerId).orElseThrow(() -> new ResourceNotFoundException("Owner " + ownerId + " not found"));

        ownerEntityMapper.map(ownerModel, ownerRequest);
        ownerRepository.save(ownerModel);
        log.info("[database] Saved owner: {}", ownerModel);
        log.info("[response from customers-service to api-gateway] PUT /owners/{}: owner updated (204 No Content)", ownerId);
    }
}

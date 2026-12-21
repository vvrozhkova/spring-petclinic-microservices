package org.springframework.samples.petclinic.customers.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.samples.petclinic.customers.model.Owner;
import org.springframework.samples.petclinic.customers.model.OwnerRepository;
import org.springframework.samples.petclinic.customers.outbox.EventTopics;
import org.springframework.samples.petclinic.customers.outbox.OutboxService;
import org.springframework.samples.petclinic.customers.web.OwnerRequest;
import org.springframework.samples.petclinic.customers.web.ResourceNotFoundException;
import org.springframework.samples.petclinic.customers.web.mapper.OwnerEntityMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class OwnerService {

    private static final Logger log = LoggerFactory.getLogger(OwnerService.class);

    private final OwnerRepository ownerRepository;
    private final OwnerEntityMapper ownerEntityMapper;
    private final OutboxService outboxService;

    public OwnerService(OwnerRepository ownerRepository, OwnerEntityMapper ownerEntityMapper, OutboxService outboxService) {
        this.ownerRepository = ownerRepository;
        this.ownerEntityMapper = ownerEntityMapper;
        this.outboxService = outboxService;
    }

    @Transactional
    public Owner createOwner(OwnerRequest ownerRequest) {
        Owner owner = ownerEntityMapper.map(new Owner(), ownerRequest);
        Owner saved = ownerRepository.save(owner);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("ownerId", saved.getId());
        data.put("firstName", saved.getFirstName());
        data.put("lastName", saved.getLastName());
        outboxService.enqueue(EventTopics.OWNERS, "Owner", String.valueOf(saved.getId()), "OwnerCreated", data);
        log.info("[database] Saved owner; [kafka:{}] queued OwnerCreated event: {}", EventTopics.OWNERS, saved);
        return saved;
    }

    public Optional<Owner> findOwner(int ownerId) {
        return ownerRepository.findById(ownerId);
    }

    public List<Owner> findAll() {
        return ownerRepository.findAll();
    }

    public void updateOwner(int ownerId, OwnerRequest ownerRequest) {
        final Owner ownerModel = ownerRepository.findById(ownerId)
            .orElseThrow(() -> new ResourceNotFoundException("Owner " + ownerId + " not found"));

        ownerEntityMapper.map(ownerModel, ownerRequest);
        ownerRepository.save(ownerModel);
        log.info("[database] Saved owner: {}", ownerModel);
    }
}

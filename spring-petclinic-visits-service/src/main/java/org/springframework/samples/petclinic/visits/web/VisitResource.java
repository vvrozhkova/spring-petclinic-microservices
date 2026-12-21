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
package org.springframework.samples.petclinic.visits.web;

import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;

import io.micrometer.core.annotation.Timed;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.samples.petclinic.visits.model.Visit;
import org.springframework.samples.petclinic.visits.model.VisitRepository;
import org.springframework.samples.petclinic.visits.outbox.EventTopics;
import org.springframework.samples.petclinic.visits.outbox.OutboxService;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * @author Juergen Hoeller
 * @author Ken Krebs
 * @author Arjen Poutsma
 * @author Michael Isvy
 * @author Maciej Szarlinski
 * @author Ramazan Sakin
 */
@RestController
@Timed("petclinic.visit")
@Tag(name = "Visits", description = "Record and query clinic visits for pets")
class VisitResource {

    private static final Logger log = LoggerFactory.getLogger(VisitResource.class);

    private final VisitRepository visitRepository;
    private final OutboxService outboxService;

    VisitResource(VisitRepository visitRepository, OutboxService outboxService) {
        this.visitRepository = visitRepository;
        this.outboxService = outboxService;
    }

    @PostMapping("owners/{ownerId}/pets/{petId}/visits")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    @Operation(summary = "Create a visit",
        description = "Records a visit for the given pet and emits a `VisitCreated` event to Kafka topic `petclinic.visits`. "
            + "`petId` is taken from the path and overrides any `petId` in the request body; `ownerId` is accepted in the path but not used. "
            + "If `date` is omitted, the current date is used.")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Visit created",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = Visit.class))),
        @ApiResponse(responseCode = "400", description = "Request body or petId is invalid")
    })
    public Visit create(
        @Valid @RequestBody Visit visit,
        @Parameter(description = "Pet identifier", example = "1")
        @PathVariable("petId") @Min(1) int petId,
        @Parameter(description = "Owner identifier from the path; not used by this operation", example = "1")
        @PathVariable("ownerId") int ownerId) {

        visit.setPetId(petId);
        log.info("[request from api-gateway to visits-service] POST /owners/*/pets/{}/visits: creating visit {}", petId, visit);
        Visit saved = visitRepository.save(visit);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("visitId", saved.getId());
        data.put("petId", saved.getPetId());
        data.put("date", saved.getDate() == null ? null
            : saved.getDate().toInstant().atZone(ZoneId.systemDefault()).toLocalDate().toString());
        data.put("description", saved.getDescription());
        outboxService.enqueue(EventTopics.VISITS, "Visit", String.valueOf(saved.getId()), "VisitCreated", data);
        log.info("[database] Saved visit; [kafka:{}] queued VisitCreated event: {}", EventTopics.VISITS, saved);
        log.info("[response from visits-service to api-gateway] POST /owners/*/pets/{}/visits: visit created {}", petId, saved);
        return saved;
    }

    @GetMapping("owners/{ownerId}/pets/{petId}/visits")
    @Operation(summary = "List visits for a pet",
        description = "Returns all visits recorded for the pet. `ownerId` is accepted in the path but not used.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Visits returned",
            content = @Content(mediaType = "application/json",
                array = @ArraySchema(schema = @Schema(implementation = Visit.class)))),
        @ApiResponse(responseCode = "400", description = "Invalid petId (must be at least 1)")
    })
    public List<Visit> read(
        @Parameter(description = "Pet identifier", example = "1")
        @PathVariable("petId") @Min(1) int petId,
        @Parameter(description = "Owner identifier from the path; not used by this operation", example = "1")
        @PathVariable("ownerId") int ownerId) {
        log.info("[request from api-gateway to visits-service] GET /owners/*/pets/{}/visits: listing visits", petId);
        List<Visit> visits = visitRepository.findByPetId(petId);
        log.info("[response from visits-service to api-gateway] GET /owners/*/pets/{}/visits: visits listed {}", petId, visits);
        return visits;
    }

    @GetMapping("pets/visits")
    @Operation(summary = "List visits for multiple pets",
        description = "Returns a wrapper containing visits for all requested pet ids. Pass `petId` multiple times (`petId=1&petId=2`) or comma-separated (`petId=1,2`).")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Visits returned",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = Visits.class))),
        @ApiResponse(responseCode = "400", description = "Missing or invalid petId parameter")
    })
    public Visits read(
        @Parameter(description = "Pet identifiers to fetch visits for", example = "1,2")
        @RequestParam("petId") List<Integer> petIds) {
        log.info("[request from api-gateway to visits-service] GET /pets/visits: listing visits for pets {}", petIds);
        final List<Visit> byPetIdIn = visitRepository.findByPetIdIn(petIds);
        Visits visits = new Visits(byPetIdIn);
        log.info("[response from visits-service to api-gateway] GET /pets/visits: visits listed {}", visits);
        return visits;
    }

    @Schema(description = "Wrapper object containing a list of visits")
    record Visits(
        @Schema(description = "Visits matching the requested pet ids")
        List<Visit> items
    ) {
    }
}

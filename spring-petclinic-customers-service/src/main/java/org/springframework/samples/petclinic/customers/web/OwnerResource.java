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
import org.springframework.samples.petclinic.customers.model.Owner;
import org.springframework.samples.petclinic.customers.service.OwnerService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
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
@Tag(name = "Owners", description = "Create, read and update pet owners")
class OwnerResource {

    private static final Logger log = LoggerFactory.getLogger(OwnerResource.class);

    private final OwnerService ownerService;

    OwnerResource(OwnerService ownerService) {
        this.ownerService = ownerService;
    }

    /**
     * Create Owner
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create an owner",
        description = "Creates a new owner and emits an `OwnerCreated` event to Kafka topic `petclinic.owners`.")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Owner created",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = Owner.class))),
        @ApiResponse(responseCode = "400", description = "Request body is missing or invalid")
    })
    public Owner createOwner(@Valid @RequestBody OwnerRequest ownerRequest) {
        log.info("[request from api-gateway to customers-service] POST /owners: creating owner {}", ownerRequest);
        Owner saved = ownerService.createOwner(ownerRequest);
        log.info("[response from customers-service to api-gateway] POST /owners: owner created {}", saved);
        return saved;
    }

    /**
     * Read single Owner
     */
    @GetMapping(value = "/{ownerId}")
    @Operation(summary = "Get an owner by ID",
        description = "Returns the owner with their pets and pet types. If no owner exists with the given id, responds with 200 OK and an empty body.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Owner found, or empty body when the owner does not exist",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = Owner.class))),
        @ApiResponse(responseCode = "400", description = "Invalid ownerId (must be at least 1)")
    })
    public Optional<Owner> findOwner(
        @Parameter(description = "Owner identifier", example = "1")
        @PathVariable("ownerId") @Min(1) int ownerId) {
        log.info("[request from api-gateway to customers-service] GET /owners/{}: finding owner", ownerId);
        Optional<Owner> owner = ownerService.findOwner(ownerId);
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
    @Operation(summary = "List all owners",
        description = "Returns all owners, each with their pets sorted by name.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Owners returned",
            content = @Content(mediaType = "application/json",
                array = @ArraySchema(schema = @Schema(implementation = Owner.class))))
    })
    public List<Owner> findAll() {
        log.info("[request from api-gateway to customers-service] GET /owners: listing owners");
        List<Owner> owners = ownerService.findAll();
        log.info("[response from customers-service to api-gateway] GET /owners: owners listed {}", owners);
        return owners;
    }

    /**
     * Update Owner
     */
    @PutMapping(value = "/{ownerId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Update an owner",
        description = "Replaces the owner's contact details. Returns 404 if the owner does not exist.")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Owner updated"),
        @ApiResponse(responseCode = "400", description = "Request body is missing or invalid"),
        @ApiResponse(responseCode = "404", description = "Owner not found")
    })
    public void updateOwner(
        @Parameter(description = "Owner identifier", example = "1")
        @PathVariable("ownerId") @Min(1) int ownerId,
        @Valid @RequestBody OwnerRequest ownerRequest) {
        log.info("[request from api-gateway to customers-service] PUT /owners/{}: updating owner {}", ownerId, ownerRequest);
        ownerService.updateOwner(ownerId, ownerRequest);
        log.info("[response from customers-service to api-gateway] PUT /owners/{}: owner updated (204 No Content)", ownerId);
    }
}

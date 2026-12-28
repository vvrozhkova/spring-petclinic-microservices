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
@Tag(name = "Владельцы", description = "Создание, просмотр и обновление владельцев питомцев")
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
    @Operation(summary = "Создать владельца",
        description = "Создаёт нового владельца и отправляет событие `OwnerCreated` в топик Kafka `petclinic.owners`. Доступно только роли `ADMIN`; ветеринар получает 403.")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Владелец создан",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = Owner.class))),
        @ApiResponse(responseCode = "400", description = "Тело запроса отсутствует или содержит ошибки"),
        @ApiResponse(responseCode = "401", description = "Токен отсутствует, недействителен или просрочен"),
        @ApiResponse(responseCode = "403", description = "Недостаточно прав: требуется роль ADMIN")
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
    @Operation(summary = "Получить владельца по ID",
        description = "Возвращает владельца с его питомцами и их типами. Если владельца с указанным id нет, отвечает 200 OK с пустым телом. Доступно любому аутентифицированному пользователю (`ADMIN` или `VET`).")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Владелец найден или пустое тело, если владелец не существует",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = Owner.class))),
        @ApiResponse(responseCode = "400", description = "Некорректный ownerId (должен быть не меньше 1)"),
        @ApiResponse(responseCode = "401", description = "Токен отсутствует, недействителен или просрочен")
    })
    public Optional<Owner> findOwner(
        @Parameter(description = "Идентификатор владельца", example = "1")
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
    @Operation(summary = "Список всех владельцев",
        description = "Возвращает всех владельцев с их питомцами, отсортированными по имени. Доступно любому аутентифицированному пользователю (`ADMIN` или `VET`).")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Список владельцев возвращён",
            content = @Content(mediaType = "application/json",
                array = @ArraySchema(schema = @Schema(implementation = Owner.class)))),
        @ApiResponse(responseCode = "401", description = "Токен отсутствует, недействителен или просрочен")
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
    @Operation(summary = "Обновить данные владельца",
        description = "Заменяет контактные данные владельца. Возвращает 404, если владелец не существует. Доступно только роли `ADMIN`; ветеринар получает 403.")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Владелец обновлён"),
        @ApiResponse(responseCode = "400", description = "Тело запроса отсутствует или содержит ошибки"),
        @ApiResponse(responseCode = "401", description = "Токен отсутствует, недействителен или просрочен"),
        @ApiResponse(responseCode = "403", description = "Недостаточно прав: требуется роль ADMIN"),
        @ApiResponse(responseCode = "404", description = "Владелец не найден")
    })
    public void updateOwner(
        @Parameter(description = "Идентификатор владельца", example = "1")
        @PathVariable("ownerId") @Min(1) int ownerId,
        @Valid @RequestBody OwnerRequest ownerRequest) {
        log.info("[request from api-gateway to customers-service] PUT /owners/{}: updating owner {}", ownerId, ownerRequest);
        ownerService.updateOwner(ownerId, ownerRequest);
        log.info("[response from customers-service to api-gateway] PUT /owners/{}: owner updated (204 No Content)", ownerId);
    }
}

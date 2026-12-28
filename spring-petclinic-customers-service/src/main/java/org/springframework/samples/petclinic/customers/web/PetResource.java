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
@Tag(name = "Питомцы", description = "Управление питомцами владельцев и справочником типов питомцев")
class PetResource {

    private static final Logger log = LoggerFactory.getLogger(PetResource.class);

    private final PetService petService;

    PetResource(PetService petService) {
        this.petService = petService;
    }

    @GetMapping("/petTypes")
    @Operation(summary = "Список типов питомцев",
        description = "Возвращает все справочные типы питомцев (например, кошка, собака, хомяк). Доступно любому аутентифицированному пользователю (`ADMIN` или `VET`).")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Список типов питомцев возвращён",
            content = @Content(mediaType = "application/json",
                array = @ArraySchema(schema = @Schema(implementation = PetType.class)))),
        @ApiResponse(responseCode = "401", description = "Токен отсутствует, недействителен или просрочен")
    })
    public List<PetType> getPetTypes() {
        log.info("[request from api-gateway to customers-service] GET /petTypes: listing pet types");
        List<PetType> petTypes = petService.getPetTypes();
        log.info("[response from customers-service to api-gateway] GET /petTypes: pet types listed {}", petTypes);
        return petTypes;
    }

    @PostMapping("/owners/{ownerId}/pets")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Добавить питомца владельцу",
        description = "Создаёт питомца для указанного владельца и отправляет событие `PetCreated` в топик Kafka `petclinic.pets`. "
            + "`typeId` проверяется по справочнику типов питомцев; если подходящего типа нет, сохранённый питомец получает тип null. Доступно только роли `ADMIN`; ветеринар получает 403.")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Питомец создан",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = Pet.class))),
        @ApiResponse(responseCode = "400", description = "Тело запроса или ownerId содержит ошибки"),
        @ApiResponse(responseCode = "401", description = "Токен отсутствует, недействителен или просрочен"),
        @ApiResponse(responseCode = "403", description = "Недостаточно прав: требуется роль ADMIN"),
        @ApiResponse(responseCode = "404", description = "Владелец не найден")
    })
    public Pet processCreationForm(
        @Valid @RequestBody PetRequest petRequest,
        @Parameter(description = "Идентификатор владельца", example = "1")
        @PathVariable("ownerId") @Min(1) int ownerId) {

        log.info("[request from api-gateway to customers-service] POST /owners/{}/pets: creating pet {}", ownerId, petRequest);
        Pet saved = petService.addPet(ownerId, petRequest);
        log.info("[response from customers-service to api-gateway] POST /owners/{}/pets: pet created {}", ownerId, saved);
        return saved;
    }

    @PutMapping("/owners/{ownerId}/pets/{petId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Обновить данные питомца",
        description = "Заменяет кличку, дату рождения и тип питомца. Питомец ищется по `petId`; `ownerId` принимается в пути, но не используется для поиска. Возвращает 404, если питомец не существует. Доступно только роли `ADMIN`; ветеринар получает 403.")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Питомец обновлён"),
        @ApiResponse(responseCode = "400", description = "Тело запроса или petId содержит ошибки"),
        @ApiResponse(responseCode = "401", description = "Токен отсутствует, недействителен или просрочен"),
        @ApiResponse(responseCode = "403", description = "Недостаточно прав: требуется роль ADMIN"),
        @ApiResponse(responseCode = "404", description = "Питомец не найден")
    })
    public void processUpdateForm(
        @Valid @RequestBody PetRequest petRequest,
        @Parameter(description = "Идентификатор питомца", example = "1")
        @PathVariable("petId") @Min(1) int petId,
        @Parameter(description = "Идентификатор владельца из пути; не используется в этой операции", example = "1")
        @PathVariable("ownerId") int ownerId) {
        log.info("[request from api-gateway to customers-service] PUT /owners/*/pets/{}: updating pet {}", petId, petRequest);
        petService.updatePet(petId, petRequest);
        log.info("[response from customers-service to api-gateway] PUT /owners/*/pets/{}: pet updated (204 No Content)", petId);
    }

    @GetMapping("owners/{ownerId}/pets/{petId}")
    @Operation(summary = "Получить данные питомца",
        description = "Возвращает данные питомца, включая полное имя владельца и тип питомца. Питомец ищется по `petId`; `ownerId` принимается в пути, но не используется для поиска. Доступно любому аутентифицированному пользователю (`ADMIN` или `VET`).")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Данные питомца возвращены",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = PetDetails.class))),
        @ApiResponse(responseCode = "401", description = "Токен отсутствует, недействителен или просрочен"),
        @ApiResponse(responseCode = "404", description = "Питомец не найден")
    })
    public PetDetails findPet(
        @Parameter(description = "Идентификатор владельца из пути; не используется в этой операции", example = "1")
        @PathVariable("ownerId") int ownerId,
        @Parameter(description = "Идентификатор питомца", example = "1")
        @PathVariable("petId") int petId) {
        log.info("[request from api-gateway to customers-service] GET /owners/*/pets/{}: finding pet", petId);
        Pet pet = petService.findPetById(petId);
        PetDetails details = new PetDetails(pet);
        log.info("[response from customers-service to api-gateway] GET /owners/*/pets/{}: pet found {}", petId, details);
        return details;
    }
}

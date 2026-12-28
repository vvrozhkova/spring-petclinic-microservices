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
package org.springframework.samples.petclinic.api.boundary.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.client.circuitbreaker.ReactiveCircuitBreaker;
import org.springframework.cloud.client.circuitbreaker.ReactiveCircuitBreakerFactory;
import org.springframework.samples.petclinic.api.application.CustomersServiceClient;
import org.springframework.samples.petclinic.api.application.VisitsServiceClient;
import org.springframework.samples.petclinic.api.dto.OwnerDetails;
import org.springframework.samples.petclinic.api.dto.Visits;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.function.Function;

/**
 * @author Maciej Szarlinski
 */
@RestController
@RequestMapping("/api/gateway")
@Tag(name = "Шлюз", description = "Эндпоинты шлюза: агрегированные данные владельца и fallback circuit breaker")
public class ApiGatewayController {

    private static final Logger log = LoggerFactory.getLogger(ApiGatewayController.class);

    private final CustomersServiceClient customersServiceClient;

    private final VisitsServiceClient visitsServiceClient;

    private final ReactiveCircuitBreakerFactory cbFactory;

    public ApiGatewayController(CustomersServiceClient customersServiceClient,
                                VisitsServiceClient visitsServiceClient,
                                ReactiveCircuitBreakerFactory cbFactory) {
        this.customersServiceClient = customersServiceClient;
        this.visitsServiceClient = visitsServiceClient;
        this.cbFactory = cbFactory;
    }

    @GetMapping(value = "owners/{ownerId}")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Получить данные владельца с питомцами и визитами",
        description = "Объединяет данные владельца и питомцев из `customers-service` с визитами из `visits-service` для всех питомцев владельца. "
            + "Если `visits-service` недоступен, circuit breaker Resilience4j возвращает владельца с пустыми списками визитов для каждого питомца. "
            + "Требует bearer-токен: шлюз проверяет токен для всех `/api/**` (кроме `POST /api/vet/auth/login`) и передаёт заголовок `Authorization` в нижележащие сервисы. Доступно любому аутентифицированному пользователю (`ADMIN` или `VET`).")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Данные владельца возвращены",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = OwnerDetails.class))),
        @ApiResponse(responseCode = "401", description = "Токен отсутствует, недействителен или просрочен"),
        @ApiResponse(responseCode = "500", description = "Не удалось получить данные владельца из customers-service")
    })
    public Mono<OwnerDetails> getOwnerDetails(
        @Parameter(description = "Идентификатор владельца", example = "1")
        final @PathVariable int ownerId) {
        log.info("Fetching owner details for owner {}", ownerId);
        return customersServiceClient.getOwner(ownerId)
            .flatMap(owner ->
                visitsServiceClient.getVisitsForPets(owner.getPetIds())
                    .transform(it -> {
                        ReactiveCircuitBreaker cb = cbFactory.create("getOwnerDetails");
                        return cb.run(it, throwable -> {
                            log.warn("Visits service unavailable for owner {}: {}", ownerId, throwable.getMessage());
                            return emptyVisitsForPets();
                        });
                    })
                    .map(addVisitsToOwner(owner))
            );

    }

    private Function<Visits, OwnerDetails> addVisitsToOwner(OwnerDetails owner) {
        return visits -> {
            owner.pets()
                .forEach(pet -> pet.visits()
                    .addAll(visits.items().stream()
                        .filter(v -> v.petId() == pet.id())
                        .toList())
                );
            return owner;
        };
    }

    private Mono<Visits> emptyVisitsForPets() {
        return Mono.just(new Visits(List.of()));
    }
}

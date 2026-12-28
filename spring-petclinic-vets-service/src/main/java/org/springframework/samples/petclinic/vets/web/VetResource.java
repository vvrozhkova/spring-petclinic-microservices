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
package org.springframework.samples.petclinic.vets.web;

import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.samples.petclinic.auth.AuthServletFilter;
import org.springframework.samples.petclinic.vets.model.Vet;
import org.springframework.samples.petclinic.vets.service.VetService;
import org.springframework.samples.petclinic.vets.service.VetService.RegisteredVet;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * @author Juergen Hoeller
 * @author Mark Fisher
 * @author Ken Krebs
 * @author Arjen Poutsma
 * @author Maciej Szarlinski
 */
@RequestMapping("/vets")
@RestController
@Tag(name = "Ветеринары", description = "Просмотр ветеринаров и их специализаций, а также регистрация нового ветеринара администратором")
class VetResource {

    private static final Logger log = LoggerFactory.getLogger(VetResource.class);

    private final VetService vetService;

    VetResource(VetService vetService) {
        this.vetService = vetService;
    }

    @GetMapping
    @Operation(summary = "Список всех ветеринаров",
        description = "Возвращает полный каталог ветеринаров со специализациями каждого, отсортированными по названию. Ответы кэшируются. "
            + "Доступно любому аутентифицированному пользователю (`ADMIN` или `VET`).")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Список ветеринаров возвращён",
            content = @Content(mediaType = "application/json",
                array = @ArraySchema(schema = @Schema(implementation = Vet.class)))),
        @ApiResponse(responseCode = "401", description = "Токен отсутствует, недействителен или просрочен")
    })
    public List<Vet> showResourcesVetList() {
        log.info("[request from api-gateway to vets-service] GET /vets: listing vets");
        List<Vet> vets = vetService.findAll();
        log.info("[response from vets-service to api-gateway] GET /vets: vets listed {}", vets);
        return vets;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Добавить ветеринара",
        description = "Создаёт ветеринара с указанными `firstName`, `lastName` и необязательным списком `specialtyIds` (неизвестные идентификаторы игнорируются). "
            + "Логин генерируется автоматически из транслитерации имени и фамилии (до 60 символов; при совпадении добавляется числовой суффикс), "
            + "пароль — случайные 6 символов `[A-Za-z0-9]`. Логин и пароль возвращаются в ответе один раз; в БД хранится только PBKDF2-хеш пароля. "
            + "Кэш справочника ветеринаров очищается. Доступно только роли `ADMIN`; для `VET` возвращается 403, без токена — 401.")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Ветеринар создан; возвращены данные, сгенерированные логин и пароль",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = VetRegistrationResponse.class))),
        @ApiResponse(responseCode = "400", description = "Тело запроса отсутствует или содержит ошибки валидации (пустые имя/фамилия, превышена длина)"),
        @ApiResponse(responseCode = "401", description = "Токен отсутствует, недействителен или просрочен"),
        @ApiResponse(responseCode = "403", description = "Недостаточно прав: требуется роль ADMIN")
    })
    public VetRegistrationResponse createVet(
        @Valid @RequestBody VetRegistrationRequest request,
        HttpServletRequest httpRequest) {
        AuthServletFilter.requireAdmin(httpRequest);
        log.info("[request from api-gateway to vets-service] POST /vets: registering veterinarian {} {}", 
            request.firstName(), request.lastName());
        RegisteredVet registered = vetService.register(request.firstName(), request.lastName(), request.specialtyIds());
        Vet vet = registered.vet();
        log.info("[response from vets-service to api-gateway] POST /vets: veterinarian registered id={}, username={}",
            vet.getId(), registered.username());
        return new VetRegistrationResponse(
            vet.getId(),
            vet.getFirstName(),
            vet.getLastName(),
            registered.username(),
            registered.password(),
            vet.getSpecialties());
    }
}

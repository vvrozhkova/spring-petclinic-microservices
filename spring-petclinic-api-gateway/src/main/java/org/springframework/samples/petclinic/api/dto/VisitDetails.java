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
package org.springframework.samples.petclinic.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * @author Maciej Szarlinski
 */
@Schema(description = "Визит питомца в клинику")
public record VisitDetails (
    @Schema(description = "Идентификатор визита", example = "1")
    Integer id,
    @Schema(description = "Идентификатор питомца", example = "1")
    Integer petId,
    @Schema(description = "Дата визита в формате yyyy-MM-dd", example = "2026-12-21")
    String date,
    @Schema(description = "Описание визита", example = "прививка от бешенства")
    String description) {
}

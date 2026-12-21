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
@Schema(description = "Clinic visit of a pet")
public record VisitDetails (
    @Schema(description = "Visit identifier", example = "1")
    Integer id,
    @Schema(description = "Pet identifier", example = "1")
    Integer petId,
    @Schema(description = "Visit date in yyyy-MM-dd format", example = "2026-12-21")
    String date,
    @Schema(description = "Visit description", example = "rabies shot")
    String description) {
}

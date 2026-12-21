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

import java.util.ArrayList;
import java.util.List;

/**
 * @author Maciej Szarlinski
 */
@Schema(description = "Данные питомца с его визитами")
public record PetDetails(
    @Schema(description = "Идентификатор питомца", example = "1")
    int id,
    @Schema(description = "Кличка питомца", example = "Leo")
    String name,
    @Schema(description = "Дата рождения питомца", example = "2010-09-07")
    String birthDate,
    @Schema(description = "Тип питомца")
    PetType type,
    @Schema(description = "Записанные визиты питомца")
    List<VisitDetails> visits) {

    public PetDetails {
        if (visits == null) {
            visits = new ArrayList<>();
        }
    }

    public static final class PetDetailsBuilder {
        private int id;
        private String name;
        private String birthDate;
        private PetType type;
        private List<VisitDetails> visits;

        private PetDetailsBuilder() {
        }

        public static PetDetailsBuilder aPetDetails() {
            return new PetDetailsBuilder();
        }

        public PetDetailsBuilder id(int id) {
            this.id = id;
            return this;
        }

        public PetDetailsBuilder name(String name) {
            this.name = name;
            return this;
        }

        public PetDetailsBuilder birthDate(String birthDate) {
            this.birthDate = birthDate;
            return this;
        }

        public PetDetailsBuilder type(PetType type) {
            this.type = type;
            return this;
        }

        public PetDetailsBuilder visits(List<VisitDetails> visits) {
            this.visits = visits;
            return this;
        }

        public PetDetails build() {
            return new PetDetails(id, name, birthDate, type, visits);
        }
    }
}

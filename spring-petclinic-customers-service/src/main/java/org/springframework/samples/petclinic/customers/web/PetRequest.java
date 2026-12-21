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

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.PastOrPresent;

import java.util.Date;

/**
 * @author mszarlinski@bravurasolutions.com on 2016-12-05.
 */
@Schema(description = "Данные питомца для создания или обновления")
public record PetRequest(
                  @Schema(description = "Дата рождения питомца в формате yyyy-MM-dd; не может быть в будущем", example = "2010-09-07")
                  @JsonFormat(pattern = "yyyy-MM-dd")
                  @PastOrPresent Date birthDate,
                  @Schema(description = "Кличка питомца (не менее 1 символа)", example = "Leo")
                  @Size(min = 1)
                  String name,
                  @Schema(description = "Идентификатор типа питомца из GET /petTypes", example = "1")
                  int typeId
) {

}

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
package org.springframework.samples.petclinic.customers.model;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.*;
import org.springframework.core.style.ToStringCreator;

/**
 * @author Juergen Hoeller
 * @author Ramazan Sakin
 * Can be Cat, Dog, Hamster...
 */
@Entity
@Table(name = "types")
@Schema(description = "Справочный тип питомца")
public class PetType {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Schema(description = "Идентификатор типа питомца", example = "1")
    private Integer id;

    @Column(name = "name")
    @Schema(description = "Название типа питомца", example = "cat")
    private String name;

    @Override
    public String toString() {
        return new ToStringCreator(this)
            .append("id", this.id)
            .append("name", this.name)
            .toString();
    }

    public Integer getId() {
        return this.id;
    }

    public String getName() {
        return this.name;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public void setName(String name) {
        this.name = name;
    }
}

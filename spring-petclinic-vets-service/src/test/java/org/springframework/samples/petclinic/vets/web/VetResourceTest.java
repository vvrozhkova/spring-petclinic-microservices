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

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.samples.petclinic.auth.AuthDefaults;
import org.springframework.samples.petclinic.auth.AuthPrincipal;
import org.springframework.samples.petclinic.auth.PasswordHasher;
import org.springframework.samples.petclinic.auth.PetclinicRole;
import org.springframework.samples.petclinic.vets.model.AdminAccountRepository;
import org.springframework.samples.petclinic.vets.model.SpecialtyRepository;
import org.springframework.samples.petclinic.vets.model.Vet;
import org.springframework.samples.petclinic.vets.model.VetRepository;
import org.springframework.samples.petclinic.vets.service.VetService;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.matchesPattern;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * @author Maciej Szarlinski
 */
@WebMvcTest(VetResource.class)
@Import({ VetService.class, PasswordHasher.class })
@ActiveProfiles("test")
class VetResourceTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    VetRepository vetRepository;

    @MockitoBean
    SpecialtyRepository specialtyRepository;

    @MockitoBean
    AdminAccountRepository adminAccountRepository;

    @Test
    void shouldGetAListOfVets() throws Exception {

        Vet vet = new Vet();
        vet.setId(1);
        vet.setFirstName("James");
        vet.setLastName("Carter");
        vet.setUsername("jamescarter");
        vet.setPasswordHash("secret-hash");

        given(vetRepository.findAll()).willReturn(List.of(vet));

        mvc.perform(get("/vets").accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").value(1))
            .andExpect(jsonPath("$[0].username").doesNotExist())
            .andExpect(jsonPath("$[0].passwordHash").doesNotExist());
    }

    @Test
    void shouldRegisterVetAsAdminAndReturnGeneratedCredentials() throws Exception {
        given(adminAccountRepository.existsByUsername("ivansidorov")).willReturn(false);
        given(vetRepository.existsByUsername("ivansidorov")).willReturn(false);
        given(vetRepository.save(any(Vet.class))).willAnswer(invocation -> {
            Vet vet = invocation.getArgument(0);
            vet.setId(7);
            return vet;
        });

        mvc.perform(post("/vets")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"firstName\":\"Иван\",\"lastName\":\"Сидоров\",\"specialtyIds\":[]}")
                .requestAttr(AuthDefaults.PRINCIPAL_ATTRIBUTE, AuthPrincipal.admin()))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value(7))
            .andExpect(jsonPath("$.firstName").value("Иван"))
            .andExpect(jsonPath("$.username").value("ivansidorov"))
            .andExpect(jsonPath("$.password").value(matchesPattern("[A-Za-z0-9]{6}")));
    }

    @Test
    void shouldRejectVetRegistrationForVeterinarian() throws Exception {
        AuthPrincipal vet = new AuthPrincipal("jamescarter", PetclinicRole.VET, 1, "James", "Carter");

        mvc.perform(post("/vets")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"firstName\":\"Иван\",\"lastName\":\"Сидоров\"}")
                .requestAttr(AuthDefaults.PRINCIPAL_ATTRIBUTE, vet))
            .andExpect(status().isForbidden());
    }

    @Test
    void shouldRejectVetRegistrationWithoutAuthentication() throws Exception {
        mvc.perform(post("/vets")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"firstName\":\"Иван\",\"lastName\":\"Сидоров\"}"))
            .andExpect(status().isUnauthorized());
    }
}

package org.springframework.samples.petclinic.genai;

import org.springframework.samples.petclinic.genai.dto.Vet;

import java.util.List;

public interface VetsClient {

    List<Vet> getAllVets();
}

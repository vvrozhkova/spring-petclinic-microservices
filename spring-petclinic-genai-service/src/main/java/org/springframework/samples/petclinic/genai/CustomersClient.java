package org.springframework.samples.petclinic.genai;

import org.springframework.samples.petclinic.genai.dto.OwnerDetails;
import org.springframework.samples.petclinic.genai.dto.PetDetails;
import org.springframework.samples.petclinic.genai.dto.PetRequest;

import java.util.List;

public interface CustomersClient {

    List<OwnerDetails> getAllOwners();

    PetDetails addPetToOwner(int ownerId, PetRequest petRequest);

    OwnerDetails addOwnerToPetclinic(OwnerRequest ownerRequest);
}

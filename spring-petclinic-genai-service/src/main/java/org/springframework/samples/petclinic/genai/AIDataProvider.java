package org.springframework.samples.petclinic.genai;

import java.util.List;

import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.samples.petclinic.genai.dto.OwnerDetails;
import org.springframework.samples.petclinic.genai.dto.PetDetails;
import org.springframework.samples.petclinic.genai.dto.PetRequest;
import org.springframework.samples.petclinic.genai.dto.Vet;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * Functions that are invoked by the LLM will use this bean to query the system of record
 * for information such as listing owners and vets, or adding pets to an owner.
 *
 * @author Oded Shopen
 */
@Service
public class AIDataProvider {

    private final VectorStore vectorStore;

    private final CustomersClient customersClient;

    public AIDataProvider(VectorStore vectorStore, CustomersClient customersClient) {
        this.vectorStore = vectorStore;
        this.customersClient = customersClient;
    }

    public List<OwnerDetails> getAllOwners() {
        return customersClient.getAllOwners();
    }

    public List<String> getVets(Vet vetRequest) throws JacksonException {
        ObjectMapper objectMapper = new ObjectMapper();
        String vetAsJson = objectMapper.writeValueAsString(vetRequest);

        int topK = 20;
        if (vetRequest == null) {
            // Provide a limit of 50 results when zero parameters are sent
            topK = 50;
        }
        SearchRequest sr = SearchRequest.builder()
            .query(vetAsJson)
            .topK(topK)
            .build();

        List<Document> topMatches = this.vectorStore.similaritySearch(sr);
        return topMatches.stream().map(Document::getFormattedContent).toList();
    }

    public PetDetails addPetToOwner(int ownerId, PetRequest petRequest) {
        return customersClient.addPetToOwner(ownerId, petRequest);
    }

    public OwnerDetails addOwnerToPetclinic(OwnerRequest ownerRequest) {
        return customersClient.addOwnerToPetclinic(ownerRequest);
    }
}

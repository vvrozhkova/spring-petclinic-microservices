package org.springframework.samples.petclinic.genai;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.samples.petclinic.genai.dto.OwnerDetails;
import org.springframework.samples.petclinic.genai.dto.PetDetails;
import org.springframework.samples.petclinic.genai.dto.PetRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.util.List;

@Component
@ConditionalOnProperty(name = "petclinic.grpc.enabled", havingValue = "false", matchIfMissing = true)
public class RestCustomersClient implements CustomersClient {

    private final RestClient restClient;

    private final DiscoveryClient discoveryClient;

    public RestCustomersClient(DiscoveryClient discoveryClient) {
        this.restClient = RestClient.builder().build();
        this.discoveryClient = discoveryClient;
    }

    @Override
    public List<OwnerDetails> getAllOwners() {
        return restClient
            .get()
            .uri(getCustomerServiceUri() + "/owners")
            .retrieve()
            .body(new ParameterizedTypeReference<>() {
            });
    }

    @Override
    public PetDetails addPetToOwner(int ownerId, PetRequest petRequest) {
        return restClient
            .post()
            .uri(getCustomerServiceUri() + "/owners/" + ownerId + "/pets")
            .body(petRequest)
            .retrieve()
            .body(PetDetails.class);
    }

    @Override
    public OwnerDetails addOwnerToPetclinic(OwnerRequest ownerRequest) {
        return restClient
            .post()
            .uri(getCustomerServiceUri() + "/owners")
            .body(ownerRequest)
            .retrieve()
            .body(OwnerDetails.class);
    }

    private URI getCustomerServiceUri() {
        return discoveryClient.getInstances("customers-service").get(0).getUri();
    }
}

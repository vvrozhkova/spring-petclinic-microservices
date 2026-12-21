package org.springframework.samples.petclinic.genai;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.samples.petclinic.genai.dto.Vet;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.List;

@Component
@ConditionalOnProperty(name = "petclinic.grpc.enabled", havingValue = "false", matchIfMissing = true)
public class RestVetsClient implements VetsClient {

    private final WebClient webClient;

    public RestVetsClient(WebClient.Builder webClientBuilder) {
        this.webClient = webClientBuilder.build();
    }

    @Override
    public List<Vet> getAllVets() {
        return webClient
            .get()
            .uri("http://vets-service/vets")
            .retrieve()
            .bodyToMono(new ParameterizedTypeReference<List<Vet>>() {})
            .block();
    }
}

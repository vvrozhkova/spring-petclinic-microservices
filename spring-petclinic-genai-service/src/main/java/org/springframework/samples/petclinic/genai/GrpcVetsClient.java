package org.springframework.samples.petclinic.genai;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.grpc.client.GrpcChannelFactory;
import org.springframework.samples.petclinic.genai.dto.Specialty;
import org.springframework.samples.petclinic.genai.dto.Vet;
import org.springframework.samples.petclinic.grpc.vets.ListVetsRequest;
import org.springframework.samples.petclinic.grpc.vets.VetsServiceGrpc;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Component
@ConditionalOnProperty(name = "petclinic.grpc.enabled", havingValue = "true")
public class GrpcVetsClient implements VetsClient {

    private final VetsServiceGrpc.VetsServiceBlockingStub blockingStub;

    public GrpcVetsClient(GrpcChannelFactory channelFactory) {
        this.blockingStub = VetsServiceGrpc.newBlockingStub(channelFactory.createChannel("vets"));
    }

    @Override
    public List<Vet> getAllVets() {
        return blockingStub.listVets(ListVetsRequest.getDefaultInstance()).getVetsList().stream()
            .map(GrpcVetsClient::toVet)
            .toList();
    }

    private static Vet toVet(org.springframework.samples.petclinic.grpc.vets.Vet vet) {
        Set<Specialty> specialties = vet.getSpecialtiesList().stream()
            .map(specialty -> new Specialty(specialty.getId(), specialty.getName()))
            .collect(Collectors.toCollection(LinkedHashSet::new));
        return new Vet(vet.getId(), vet.getFirstName(), vet.getLastName(), specialties);
    }
}

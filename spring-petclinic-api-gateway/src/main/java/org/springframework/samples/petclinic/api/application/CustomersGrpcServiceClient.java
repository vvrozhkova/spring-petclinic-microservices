package org.springframework.samples.petclinic.api.application;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.grpc.client.GrpcChannelFactory;
import org.springframework.samples.petclinic.api.dto.OwnerDetails;
import org.springframework.samples.petclinic.api.dto.PetDetails;
import org.springframework.samples.petclinic.grpc.customers.CustomersServiceGrpc;
import org.springframework.samples.petclinic.grpc.customers.GetOwnerRequest;
import org.springframework.samples.petclinic.grpc.customers.Owner;
import org.springframework.samples.petclinic.grpc.customers.Pet;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
@ConditionalOnProperty(name = "petclinic.grpc.enabled", havingValue = "true")
public class CustomersGrpcServiceClient implements CustomersServiceClient {

    private final CustomersServiceGrpc.CustomersServiceStub stub;

    public CustomersGrpcServiceClient(GrpcChannelFactory channelFactory) {
        this.stub = CustomersServiceGrpc.newStub(channelFactory.createChannel("customers"));
    }

    @Override
    public Mono<OwnerDetails> getOwner(final int ownerId) {
        GetOwnerRequest request = GetOwnerRequest.newBuilder().setOwnerId(ownerId).build();
        return GrpcMono.<Owner>from(observer -> stub.getOwner(request, observer))
            .map(CustomersGrpcServiceClient::toOwnerDetails)
            .onErrorResume(GrpcMono::isNotFound, error -> Mono.empty());
    }

    private static OwnerDetails toOwnerDetails(Owner owner) {
        return new OwnerDetails(
            owner.getId(),
            owner.getFirstName(),
            owner.getLastName(),
            owner.getAddress(),
            owner.getCity(),
            owner.getTelephone(),
            owner.getPetsList().stream().map(CustomersGrpcServiceClient::toPetDetails).toList());
    }

    private static PetDetails toPetDetails(Pet pet) {
        org.springframework.samples.petclinic.api.dto.PetType type = pet.hasType()
            ? new org.springframework.samples.petclinic.api.dto.PetType(pet.getType().getName())
            : null;
        String birthDate = pet.getBirthDate().isEmpty() ? null : pet.getBirthDate();
        return new PetDetails(pet.getId(), pet.getName(), birthDate, type, null);
    }
}

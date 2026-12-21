package org.springframework.samples.petclinic.genai;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.grpc.client.GrpcChannelFactory;
import org.springframework.samples.petclinic.genai.dto.OwnerDetails;
import org.springframework.samples.petclinic.genai.dto.PetDetails;
import org.springframework.samples.petclinic.genai.dto.PetRequest;
import org.springframework.samples.petclinic.grpc.customers.AddPetRequest;
import org.springframework.samples.petclinic.grpc.customers.CreateOwnerRequest;
import org.springframework.samples.petclinic.grpc.customers.CustomersServiceGrpc;
import org.springframework.samples.petclinic.grpc.customers.ListOwnersRequest;
import org.springframework.samples.petclinic.grpc.customers.Owner;
import org.springframework.samples.petclinic.grpc.customers.Pet;
import org.springframework.stereotype.Component;

import java.time.ZoneId;
import java.util.Date;
import java.util.List;

@Component
@ConditionalOnProperty(name = "petclinic.grpc.enabled", havingValue = "true")
public class GrpcCustomersClient implements CustomersClient {

    private final CustomersServiceGrpc.CustomersServiceBlockingStub blockingStub;

    public GrpcCustomersClient(GrpcChannelFactory channelFactory) {
        this.blockingStub = CustomersServiceGrpc.newBlockingStub(channelFactory.createChannel("customers"));
    }

    @Override
    public List<OwnerDetails> getAllOwners() {
        return blockingStub.listOwners(ListOwnersRequest.getDefaultInstance()).getOwnersList().stream()
            .map(GrpcCustomersClient::toOwnerDetails)
            .toList();
    }

    @Override
    public PetDetails addPetToOwner(int ownerId, PetRequest petRequest) {
        AddPetRequest request = AddPetRequest.newBuilder()
            .setOwnerId(ownerId)
            .setName(nullToEmpty(petRequest.name()))
            .setBirthDate(formatDate(petRequest.birthDate()))
            .setTypeId(petRequest.typeId())
            .build();
        return toPetDetails(blockingStub.addPet(request));
    }

    @Override
    public OwnerDetails addOwnerToPetclinic(OwnerRequest ownerRequest) {
        CreateOwnerRequest request = CreateOwnerRequest.newBuilder()
            .setFirstName(nullToEmpty(ownerRequest.firstName()))
            .setLastName(nullToEmpty(ownerRequest.lastName()))
            .setAddress(nullToEmpty(ownerRequest.address()))
            .setCity(nullToEmpty(ownerRequest.city()))
            .setTelephone(nullToEmpty(ownerRequest.telephone()))
            .build();
        return toOwnerDetails(blockingStub.createOwner(request));
    }

    private static OwnerDetails toOwnerDetails(Owner owner) {
        return new OwnerDetails(
            owner.getId(),
            owner.getFirstName(),
            owner.getLastName(),
            owner.getAddress(),
            owner.getCity(),
            owner.getTelephone(),
            owner.getPetsList().stream().map(GrpcCustomersClient::toPetDetails).toList());
    }

    private static PetDetails toPetDetails(Pet pet) {
        org.springframework.samples.petclinic.genai.dto.PetType type = pet.hasType()
            ? new org.springframework.samples.petclinic.genai.dto.PetType(pet.getType().getName())
            : null;
        String birthDate = pet.getBirthDate().isEmpty() ? null : pet.getBirthDate();
        return new PetDetails(pet.getId(), pet.getName(), birthDate, type, null);
    }

    private static String formatDate(Date date) {
        if (date == null) {
            return "";
        }
        if (date instanceof java.sql.Date sqlDate) {
            return sqlDate.toLocalDate().toString();
        }
        return date.toInstant().atZone(ZoneId.systemDefault()).toLocalDate().toString();
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}

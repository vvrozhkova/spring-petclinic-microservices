package org.springframework.samples.petclinic.genai;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.grpc.client.GrpcChannelFactory;
import org.springframework.samples.petclinic.genai.dto.OwnerDetails;
import org.springframework.samples.petclinic.genai.dto.PetDetails;
import org.springframework.samples.petclinic.genai.dto.PetRequest;
import org.springframework.samples.petclinic.genai.dto.Vet;
import org.springframework.samples.petclinic.grpc.customers.AddPetRequest;
import org.springframework.samples.petclinic.grpc.customers.CreateOwnerRequest;
import org.springframework.samples.petclinic.grpc.customers.CustomersServiceGrpc;
import org.springframework.samples.petclinic.grpc.customers.ListOwnersRequest;
import org.springframework.samples.petclinic.grpc.customers.ListOwnersResponse;
import org.springframework.samples.petclinic.grpc.vets.ListVetsRequest;
import org.springframework.samples.petclinic.grpc.vets.ListVetsResponse;
import org.springframework.samples.petclinic.grpc.vets.Specialty;
import org.springframework.samples.petclinic.grpc.vets.VetsServiceGrpc;

import java.io.IOException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GrpcClientsTest {

    private Server server;
    private ManagedChannel channel;
    private GrpcChannelFactory channelFactory;

    @BeforeEach
    void setUp() throws IOException {
        server = ServerBuilder.forPort(0)
            .addService(new CustomersServiceGrpc.CustomersServiceImplBase() {
                @Override
                public void listOwners(ListOwnersRequest request, StreamObserver<ListOwnersResponse> responseObserver) {
                    responseObserver.onNext(ListOwnersResponse.newBuilder()
                        .addOwners(org.springframework.samples.petclinic.grpc.customers.Owner.newBuilder()
                            .setId(1)
                            .setFirstName("George")
                            .setLastName("Franklin")
                            .setAddress("110 W. Liberty St.")
                            .setCity("Madison")
                            .setTelephone("6085551023")
                            .addPets(org.springframework.samples.petclinic.grpc.customers.Pet.newBuilder()
                                .setId(1)
                                .setName("Leo")
                                .setBirthDate("2000-09-07")
                                .setType(org.springframework.samples.petclinic.grpc.customers.PetType.newBuilder()
                                    .setId(1)
                                    .setName("cat"))))
                        .build());
                    responseObserver.onCompleted();
                }

                @Override
                public void createOwner(CreateOwnerRequest request, StreamObserver<org.springframework.samples.petclinic.grpc.customers.Owner> responseObserver) {
                    responseObserver.onNext(org.springframework.samples.petclinic.grpc.customers.Owner.newBuilder()
                        .setId(11)
                        .setFirstName(request.getFirstName())
                        .setLastName(request.getLastName())
                        .setAddress(request.getAddress())
                        .setCity(request.getCity())
                        .setTelephone(request.getTelephone())
                        .build());
                    responseObserver.onCompleted();
                }

                @Override
                public void addPet(AddPetRequest request, StreamObserver<org.springframework.samples.petclinic.grpc.customers.Pet> responseObserver) {
                    responseObserver.onNext(org.springframework.samples.petclinic.grpc.customers.Pet.newBuilder()
                        .setId(14)
                        .setName(request.getName())
                        .setBirthDate(request.getBirthDate())
                        .setType(org.springframework.samples.petclinic.grpc.customers.PetType.newBuilder()
                            .setId(request.getTypeId())
                            .setName("dog"))
                        .build());
                    responseObserver.onCompleted();
                }
            })
            .addService(new VetsServiceGrpc.VetsServiceImplBase() {
                @Override
                public void listVets(ListVetsRequest request, StreamObserver<ListVetsResponse> responseObserver) {
                    responseObserver.onNext(ListVetsResponse.newBuilder()
                        .addVets(org.springframework.samples.petclinic.grpc.vets.Vet.newBuilder()
                            .setId(2)
                            .setFirstName("Helen")
                            .setLastName("Leary")
                            .addSpecialties(Specialty.newBuilder().setId(1).setName("radiology")))
                        .build());
                    responseObserver.onCompleted();
                }
            })
            .build()
            .start();
        channel = ManagedChannelBuilder.forAddress("localhost", server.getPort()).usePlaintext().build();
        channelFactory = mock(GrpcChannelFactory.class);
        when(channelFactory.createChannel("customers")).thenReturn(channel);
        when(channelFactory.createChannel("vets")).thenReturn(channel);
    }

    @AfterEach
    void tearDown() throws InterruptedException {
        channel.shutdownNow();
        server.shutdownNow();
        server.awaitTermination();
    }

    @Test
    void mapsOwnersPetsAndVetsFromGrpc() {
        GrpcCustomersClient customersClient = new GrpcCustomersClient(channelFactory);

        List<OwnerDetails> owners = customersClient.getAllOwners();
        assertThat(owners).hasSize(1);
        assertThat(owners.get(0).firstName()).isEqualTo("George");
        assertThat(owners.get(0).pets()).hasSize(1);
        assertThat(owners.get(0).pets().get(0).name()).isEqualTo("Leo");
        assertThat(owners.get(0).pets().get(0).type().name()).isEqualTo("cat");

        Date birthDate = Date.from(LocalDate.of(2020, 1, 2).atStartOfDay(ZoneId.systemDefault()).toInstant());
        PetDetails pet = customersClient.addPetToOwner(11, new PetRequest(birthDate, "Byte", 2));
        assertThat(pet.id()).isEqualTo(14);
        assertThat(pet.name()).isEqualTo("Byte");
        assertThat(pet.birthDate()).isEqualTo("2020-01-02");
        assertThat(pet.type().name()).isEqualTo("dog");

        OwnerDetails created = customersClient.addOwnerToPetclinic(
            new OwnerRequest("Ada", "Lovelace", "1 Street", "London", "5551234567"));
        assertThat(created.id()).isEqualTo(11);
        assertThat(created.firstName()).isEqualTo("Ada");
        assertThat(created.lastName()).isEqualTo("Lovelace");

        GrpcVetsClient vetsClient = new GrpcVetsClient(channelFactory);
        List<Vet> vets = vetsClient.getAllVets();
        assertThat(vets).hasSize(1);
        assertThat(vets.get(0).firstName()).isEqualTo("Helen");
        assertThat(vets.get(0).specialties())
            .extracting(org.springframework.samples.petclinic.genai.dto.Specialty::name)
            .containsExactly("radiology");
    }
}

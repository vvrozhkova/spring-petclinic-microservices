package org.springframework.samples.petclinic.api.application;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.grpc.client.GrpcChannelFactory;
import org.springframework.samples.petclinic.api.dto.OwnerDetails;
import org.springframework.samples.petclinic.api.dto.Visits;
import org.springframework.samples.petclinic.grpc.customers.CustomersServiceGrpc;
import org.springframework.samples.petclinic.grpc.customers.GetOwnerRequest;
import org.springframework.samples.petclinic.grpc.customers.Owner;
import org.springframework.samples.petclinic.grpc.customers.Pet;
import org.springframework.samples.petclinic.grpc.customers.PetType;
import org.springframework.samples.petclinic.grpc.visits.ListVisitsForPetsRequest;
import org.springframework.samples.petclinic.grpc.visits.ListVisitsForPetsResponse;
import org.springframework.samples.petclinic.grpc.visits.VisitsServiceGrpc;

import java.io.IOException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GrpcServiceClientsTest {

    private Server server;
    private ManagedChannel channel;
    private GrpcChannelFactory channelFactory;

    @BeforeEach
    void setUp() throws IOException {
        server = ServerBuilder.forPort(0)
            .addService(new CustomersServiceGrpc.CustomersServiceImplBase() {
                @Override
                public void getOwner(GetOwnerRequest request, StreamObserver<Owner> responseObserver) {
                    if (request.getOwnerId() == 1) {
                        responseObserver.onNext(Owner.newBuilder()
                            .setId(1)
                            .setFirstName("George")
                            .setLastName("Franklin")
                            .setAddress("110 W. Liberty St.")
                            .setCity("Madison")
                            .setTelephone("6085551023")
                            .addPets(Pet.newBuilder()
                                .setId(1)
                                .setName("Leo")
                                .setBirthDate("2000-09-07")
                                .setType(PetType.newBuilder().setId(1).setName("cat")))
                            .build());
                        responseObserver.onCompleted();
                    } else {
                        responseObserver.onError(Status.NOT_FOUND.withDescription("Owner not found").asRuntimeException());
                    }
                }
            })
            .addService(new VisitsServiceGrpc.VisitsServiceImplBase() {
                @Override
                public void listVisitsForPets(ListVisitsForPetsRequest request, StreamObserver<ListVisitsForPetsResponse> responseObserver) {
                    if (request.getPetIdsList().contains(999)) {
                        responseObserver.onError(Status.INTERNAL.withDescription("boom").asRuntimeException());
                        return;
                    }
                    ListVisitsForPetsResponse.Builder response = ListVisitsForPetsResponse.newBuilder();
                    if (request.getPetIdsList().contains(1)) {
                        response.addVisits(org.springframework.samples.petclinic.grpc.visits.Visit.newBuilder()
                            .setId(5)
                            .setPetId(1)
                            .setDate("2018-11-15")
                            .setDescription("test visit"));
                    }
                    responseObserver.onNext(response.build());
                    responseObserver.onCompleted();
                }
            })
            .build()
            .start();
        channel = ManagedChannelBuilder.forAddress("localhost", server.getPort()).usePlaintext().build();
        channelFactory = mock(GrpcChannelFactory.class);
        when(channelFactory.createChannel("customers")).thenReturn(channel);
        when(channelFactory.createChannel("visits")).thenReturn(channel);
    }

    @AfterEach
    void tearDown() throws InterruptedException {
        channel.shutdownNow();
        server.shutdownNow();
        server.awaitTermination();
    }

    @Test
    void mapsOwnerAndVisitsFromGrpc() {
        CustomersGrpcServiceClient customersClient = new CustomersGrpcServiceClient(channelFactory);
        OwnerDetails owner = customersClient.getOwner(1).block();

        assertThat(owner).isNotNull();
        assertThat(owner.firstName()).isEqualTo("George");
        assertThat(owner.lastName()).isEqualTo("Franklin");
        assertThat(owner.pets()).hasSize(1);
        assertThat(owner.pets().get(0).name()).isEqualTo("Leo");
        assertThat(owner.pets().get(0).birthDate()).isEqualTo("2000-09-07");
        assertThat(owner.pets().get(0).type().name()).isEqualTo("cat");

        VisitsGrpcServiceClient visitsClient = new VisitsGrpcServiceClient(channelFactory);
        Visits visits = visitsClient.getVisitsForPets(List.of(1)).block();

        assertThat(visits).isNotNull();
        assertThat(visits.items()).hasSize(1);
        assertThat(visits.items().get(0).petId()).isEqualTo(1);
        assertThat(visits.items().get(0).date()).isEqualTo("2018-11-15");
        assertThat(visits.items().get(0).description()).isEqualTo("test visit");
    }

    @Test
    void mapsNotFoundToEmptyMonoLikeRest() {
        CustomersGrpcServiceClient customersClient = new CustomersGrpcServiceClient(channelFactory);

        assertThat(customersClient.getOwner(999).block()).isNull();
    }

    @Test
    void propagatesOtherGrpcErrors() {
        VisitsGrpcServiceClient visitsClient = new VisitsGrpcServiceClient(channelFactory);

        assertThatThrownBy(() -> visitsClient.getVisitsForPets(List.of(999)).block())
            .isInstanceOf(StatusRuntimeException.class);
    }
}

package org.springframework.samples.petclinic.customers.grpc;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.grpc.server.lifecycle.GrpcServerLifecycle;
import org.springframework.samples.petclinic.grpc.customers.AddPetRequest;
import org.springframework.samples.petclinic.grpc.customers.CreateOwnerRequest;
import org.springframework.samples.petclinic.grpc.customers.CustomersServiceGrpc;
import org.springframework.samples.petclinic.grpc.customers.GetOwnerRequest;
import org.springframework.samples.petclinic.grpc.customers.ListOwnersRequest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ActiveProfiles("test")
@SpringBootTest(properties = {
    "petclinic.grpc.enabled=true",
    "spring.grpc.server.port=0"
})
class CustomersGrpcIntegrationTest {

    @Autowired
    private GrpcServerLifecycle serverLifecycle;

    private ManagedChannel channel;
    private CustomersServiceGrpc.CustomersServiceBlockingStub stub;

    @BeforeEach
    void setUp() {
        assertThat(serverLifecycle.isRunning()).isTrue();
        channel = ManagedChannelBuilder.forAddress("localhost", serverLifecycle.getPort())
            .usePlaintext()
            .build();
        stub = CustomersServiceGrpc.newBlockingStub(channel);
    }

    @AfterEach
    void tearDown() {
        channel.shutdownNow();
    }

    @Test
    void getsAndListsOwners() {
        var owner = stub.getOwner(GetOwnerRequest.newBuilder().setOwnerId(1).build());

        assertThat(owner.getId()).isEqualTo(1);
        assertThat(owner.getFirstName()).isEqualTo("George");
        assertThat(owner.getLastName()).isEqualTo("Franklin");
        assertThat(owner.getPetsCount()).isEqualTo(1);
        assertThat(owner.getPets(0).getName()).isEqualTo("Leo");
        assertThat(owner.getPets(0).getType().getName()).isEqualTo("cat");

        var owners = stub.listOwners(ListOwnersRequest.getDefaultInstance());
        assertThat(owners.getOwnersCount()).isGreaterThanOrEqualTo(10);
    }

    @Test
    void createsOwnerAndAddsPet() {
        var created = stub.createOwner(CreateOwnerRequest.newBuilder()
            .setFirstName("Ada")
            .setLastName("Lovelace")
            .setAddress("1 Analytical Engine Way")
            .setCity("London")
            .setTelephone("5551234567")
            .build());

        assertThat(created.getId()).isPositive();
        assertThat(created.getFirstName()).isEqualTo("Ada");

        var pet = stub.addPet(AddPetRequest.newBuilder()
            .setOwnerId(created.getId())
            .setName("Byte")
            .setBirthDate("2020-01-02")
            .setTypeId(2)
            .build());

        assertThat(pet.getId()).isPositive();
        assertThat(pet.getName()).isEqualTo("Byte");
        assertThat(pet.getBirthDate()).isEqualTo("2020-01-02");
        assertThat(pet.getType().getName()).isEqualTo("dog");
    }

    @Test
    void returnsNotFoundForMissingOwner() {
        assertThatThrownBy(() -> stub.getOwner(GetOwnerRequest.newBuilder().setOwnerId(999).build()))
            .isInstanceOfSatisfying(StatusRuntimeException.class, ex ->
                assertThat(ex.getStatus().getCode()).isEqualTo(Status.Code.NOT_FOUND));
    }

    @Test
    void returnsInvalidArgumentForInvalidRequest() {
        assertThatThrownBy(() -> stub.getOwner(GetOwnerRequest.newBuilder().setOwnerId(0).build()))
            .isInstanceOfSatisfying(StatusRuntimeException.class, ex ->
                assertThat(ex.getStatus().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT));

        assertThatThrownBy(() -> stub.createOwner(CreateOwnerRequest.newBuilder()
            .setFirstName("")
            .setLastName("")
            .setAddress("")
            .setCity("")
            .setTelephone("not-a-number")
            .build()))
            .isInstanceOfSatisfying(StatusRuntimeException.class, ex ->
                assertThat(ex.getStatus().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT));
    }
}

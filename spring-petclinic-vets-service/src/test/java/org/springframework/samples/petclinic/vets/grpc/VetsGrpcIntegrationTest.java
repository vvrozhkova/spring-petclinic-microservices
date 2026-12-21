package org.springframework.samples.petclinic.vets.grpc;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.grpc.server.lifecycle.GrpcServerLifecycle;
import org.springframework.samples.petclinic.grpc.vets.ListVetsRequest;
import org.springframework.samples.petclinic.grpc.vets.VetsServiceGrpc;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@ActiveProfiles("test")
@SpringBootTest(properties = {
    "petclinic.grpc.enabled=true",
    "spring.grpc.server.port=0"
})
class VetsGrpcIntegrationTest {

    @Autowired
    private GrpcServerLifecycle serverLifecycle;

    private ManagedChannel channel;
    private VetsServiceGrpc.VetsServiceBlockingStub stub;

    @BeforeEach
    void setUp() {
        assertThat(serverLifecycle.isRunning()).isTrue();
        channel = ManagedChannelBuilder.forAddress("localhost", serverLifecycle.getPort())
            .usePlaintext()
            .build();
        stub = VetsServiceGrpc.newBlockingStub(channel);
    }

    @AfterEach
    void tearDown() {
        channel.shutdownNow();
    }

    @Test
    void listsVetsWithSpecialties() {
        var response = stub.listVets(ListVetsRequest.getDefaultInstance());

        assertThat(response.getVetsCount()).isGreaterThanOrEqualTo(6);
        var stevens = response.getVetsList().stream()
            .filter(vet -> vet.getLastName().equals("Stevens"))
            .findFirst()
            .orElseThrow();
        assertThat(stevens.getFirstName()).isEqualTo("Henry");
        assertThat(stevens.getSpecialtiesList())
            .extracting(org.springframework.samples.petclinic.grpc.vets.Specialty::getName)
            .containsExactly("radiology");
    }
}

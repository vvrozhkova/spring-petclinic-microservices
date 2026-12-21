package org.springframework.samples.petclinic.visits.grpc;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.grpc.server.lifecycle.GrpcServerLifecycle;
import org.springframework.samples.petclinic.grpc.visits.ListVisitsForPetsRequest;
import org.springframework.samples.petclinic.grpc.visits.VisitsServiceGrpc;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@ActiveProfiles("test")
@SpringBootTest(properties = {
    "petclinic.grpc.enabled=true",
    "spring.grpc.server.port=0"
})
class VisitsGrpcIntegrationTest {

    @Autowired
    private GrpcServerLifecycle serverLifecycle;

    private ManagedChannel channel;
    private VisitsServiceGrpc.VisitsServiceBlockingStub stub;

    @BeforeEach
    void setUp() {
        assertThat(serverLifecycle.isRunning()).isTrue();
        channel = ManagedChannelBuilder.forAddress("localhost", serverLifecycle.getPort())
            .usePlaintext()
            .build();
        stub = VisitsServiceGrpc.newBlockingStub(channel);
    }

    @AfterEach
    void tearDown() {
        channel.shutdownNow();
    }

    @Test
    void listsVisitsForPets() {
        var response = stub.listVisitsForPets(ListVisitsForPetsRequest.newBuilder().addPetIds(7).build());

        assertThat(response.getVisitsList()).hasSize(2);
        assertThat(response.getVisitsList()).extracting(org.springframework.samples.petclinic.grpc.visits.Visit::getDescription)
            .containsExactlyInAnyOrder("rabies shot", "spayed");
        assertThat(response.getVisitsList()).allSatisfy(visit -> {
            assertThat(visit.getPetId()).isEqualTo(7);
            assertThat(visit.getDate()).isNotBlank();
        });
    }

    @Test
    void returnsEmptyListForNoPets() {
        var response = stub.listVisitsForPets(ListVisitsForPetsRequest.getDefaultInstance());

        assertThat(response.getVisitsCount()).isZero();
    }
}

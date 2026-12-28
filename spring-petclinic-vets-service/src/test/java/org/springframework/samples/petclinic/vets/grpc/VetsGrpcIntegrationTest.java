package org.springframework.samples.petclinic.vets.grpc;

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
import org.springframework.samples.petclinic.auth.AuthPrincipal;
import org.springframework.samples.petclinic.auth.PetclinicRole;
import org.springframework.samples.petclinic.grpc.vets.CreateVetRequest;
import org.springframework.samples.petclinic.grpc.vets.CreateVetResponse;
import org.springframework.samples.petclinic.grpc.vets.ListVetsRequest;
import org.springframework.samples.petclinic.grpc.vets.VetsServiceGrpc;
import org.springframework.samples.petclinic.vets.service.AuthService;
import org.springframework.test.context.ActiveProfiles;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ActiveProfiles("test")
@SpringBootTest(properties = {
    "petclinic.grpc.enabled=true",
    "spring.grpc.server.port=0"
})
class VetsGrpcIntegrationTest {

    @Autowired
    private GrpcServerLifecycle serverLifecycle;

    @Autowired
    private AuthService authService;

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

    @Test
    void registersVetWithGeneratedCredentialsAndKnownSpecialties() {
        CreateVetResponse response = stub.createVet(CreateVetRequest.newBuilder()
            .setFirstName("Анна")
            .setLastName("Петрова")
            .addSpecialtyIds(2)
            .addSpecialtyIds(999)
            .addSpecialtyIds(1)
            .build());

        assertThat(response.getId()).isPositive();
        assertThat(response.getFirstName()).isEqualTo("Анна");
        assertThat(response.getLastName()).isEqualTo("Петрова");
        assertThat(response.getUsername()).isEqualTo("annapetrova");
        assertThat(response.getPassword()).matches("[A-Za-z0-9]{6}");
        assertThat(response.getSpecialtiesList())
            .extracting(org.springframework.samples.petclinic.grpc.vets.Specialty::getName)
            .containsExactly("radiology", "surgery");

        Optional<AuthPrincipal> principal = authService.authenticate(response.getUsername(), response.getPassword());
        assertThat(principal).isPresent();
        assertThat(principal.get().role()).isEqualTo(PetclinicRole.VET);
        assertThat(principal.get().vetId()).isEqualTo(response.getId());

        var vets = stub.listVets(ListVetsRequest.getDefaultInstance());
        var created = vets.getVetsList().stream()
            .filter(vet -> vet.getId() == response.getId())
            .findFirst()
            .orElseThrow();
        assertThat(created.getFirstName()).isEqualTo("Анна");
        assertThat(created.getLastName()).isEqualTo("Петрова");
        assertThat(created.getSpecialtiesList())
            .extracting(org.springframework.samples.petclinic.grpc.vets.Specialty::getName)
            .containsExactly("radiology", "surgery");
    }

    @Test
    void generatesUniqueUsernameWhenBaseUsernameIsTaken() {
        CreateVetResponse response = stub.createVet(CreateVetRequest.newBuilder()
            .setFirstName("James")
            .setLastName("Carter")
            .build());

        assertThat(response.getUsername()).isEqualTo("jamescarter2");
        assertThat(response.getSpecialtiesList()).isEmpty();
    }

    @Test
    void returnsInvalidArgumentForInvalidRegistrationRequest() {
        assertThatThrownBy(() -> stub.createVet(CreateVetRequest.newBuilder()
            .setFirstName("")
            .setLastName("Петрова")
            .build()))
            .isInstanceOfSatisfying(StatusRuntimeException.class, ex -> {
                assertThat(ex.getStatus().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT);
                assertThat(ex.getStatus().getDescription()).contains("firstName");
            });

        assertThatThrownBy(() -> stub.createVet(CreateVetRequest.newBuilder()
            .setFirstName("А".repeat(31))
            .setLastName("Петрова")
            .build()))
            .isInstanceOfSatisfying(StatusRuntimeException.class, ex -> {
                assertThat(ex.getStatus().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT);
                assertThat(ex.getStatus().getDescription()).contains("firstName");
            });
    }
}

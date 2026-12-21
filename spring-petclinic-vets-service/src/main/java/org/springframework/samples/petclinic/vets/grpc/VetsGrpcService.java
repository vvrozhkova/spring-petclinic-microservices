package org.springframework.samples.petclinic.vets.grpc;

import io.grpc.stub.StreamObserver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.grpc.server.service.GrpcService;
import org.springframework.samples.petclinic.grpc.vets.ListVetsRequest;
import org.springframework.samples.petclinic.grpc.vets.ListVetsResponse;
import org.springframework.samples.petclinic.grpc.vets.Specialty;
import org.springframework.samples.petclinic.grpc.vets.Vet;
import org.springframework.samples.petclinic.grpc.vets.VetsServiceGrpc;
import org.springframework.samples.petclinic.vets.service.VetService;
import org.springframework.stereotype.Service;

@GrpcService
@Service
@ConditionalOnProperty(name = "petclinic.grpc.enabled", havingValue = "true")
public class VetsGrpcService extends VetsServiceGrpc.VetsServiceImplBase {

    private static final Logger log = LoggerFactory.getLogger(VetsGrpcService.class);

    private final VetService vetService;

    public VetsGrpcService(VetService vetService) {
        this.vetService = vetService;
    }

    @Override
    public void listVets(ListVetsRequest request, StreamObserver<ListVetsResponse> responseObserver) {
        log.info("[request from genai-service to vets-service] gRPC ListVets: listing vets");
        try {
            ListVetsResponse.Builder response = ListVetsResponse.newBuilder();
            for (org.springframework.samples.petclinic.vets.model.Vet vet : vetService.findAll()) {
                response.addVets(toProtoVet(vet));
            }
            ListVetsResponse result = response.build();
            log.info("[response from vets-service to genai-service] gRPC ListVets: vets listed {}", result);
            responseObserver.onNext(result);
            responseObserver.onCompleted();
        } catch (RuntimeException ex) {
            log.warn("[response from vets-service to genai-service] gRPC ListVets: error - {}",
                ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName());
            throw ex;
        }
    }

    private static Vet toProtoVet(org.springframework.samples.petclinic.vets.model.Vet vet) {
        Vet.Builder builder = Vet.newBuilder()
            .setId(vet.getId() == null ? 0 : vet.getId())
            .setFirstName(nullToEmpty(vet.getFirstName()))
            .setLastName(nullToEmpty(vet.getLastName()));
        for (org.springframework.samples.petclinic.vets.model.Specialty specialty : vet.getSpecialties()) {
            builder.addSpecialties(toProtoSpecialty(specialty));
        }
        return builder.build();
    }

    private static Specialty toProtoSpecialty(org.springframework.samples.petclinic.vets.model.Specialty specialty) {
        return Specialty.newBuilder()
            .setId(specialty.getId() == null ? 0 : specialty.getId())
            .setName(nullToEmpty(specialty.getName()))
            .build();
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}

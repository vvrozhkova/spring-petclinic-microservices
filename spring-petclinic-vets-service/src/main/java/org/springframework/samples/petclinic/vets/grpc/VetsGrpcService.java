package org.springframework.samples.petclinic.vets.grpc;

import io.grpc.stub.StreamObserver;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.grpc.server.service.GrpcService;
import org.springframework.samples.petclinic.grpc.vets.CreateVetRequest;
import org.springframework.samples.petclinic.grpc.vets.CreateVetResponse;
import org.springframework.samples.petclinic.grpc.vets.ListVetsRequest;
import org.springframework.samples.petclinic.grpc.vets.ListVetsResponse;
import org.springframework.samples.petclinic.grpc.vets.Specialty;
import org.springframework.samples.petclinic.grpc.vets.Vet;
import org.springframework.samples.petclinic.grpc.vets.VetsServiceGrpc;
import org.springframework.samples.petclinic.vets.service.VetService;
import org.springframework.samples.petclinic.vets.service.VetService.RegisteredVet;
import org.springframework.samples.petclinic.vets.web.VetRegistrationRequest;
import org.springframework.stereotype.Service;

import java.util.Set;

@GrpcService
@Service
@ConditionalOnProperty(name = "petclinic.grpc.enabled", havingValue = "true")
public class VetsGrpcService extends VetsServiceGrpc.VetsServiceImplBase {

    private static final Logger log = LoggerFactory.getLogger(VetsGrpcService.class);

    private final VetService vetService;
    private final Validator validator;

    public VetsGrpcService(VetService vetService, Validator validator) {
        this.vetService = vetService;
        this.validator = validator;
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

    @Override
    public void createVet(CreateVetRequest request, StreamObserver<CreateVetResponse> responseObserver) {
        VetRegistrationRequest registrationRequest = new VetRegistrationRequest(
            request.getFirstName(),
            request.getLastName(),
            request.getSpecialtyIdsList());
        validate(registrationRequest);
        log.info("[request to vets-service] gRPC CreateVet: registering veterinarian {} {}",
            request.getFirstName(), request.getLastName());
        RegisteredVet registered = vetService.register(
            registrationRequest.firstName(),
            registrationRequest.lastName(),
            registrationRequest.specialtyIds());
        org.springframework.samples.petclinic.vets.model.Vet saved = registered.vet();
        CreateVetResponse.Builder response = CreateVetResponse.newBuilder()
            .setId(saved.getId() == null ? 0 : saved.getId())
            .setFirstName(nullToEmpty(saved.getFirstName()))
            .setLastName(nullToEmpty(saved.getLastName()))
            .setUsername(nullToEmpty(registered.username()))
            .setPassword(nullToEmpty(registered.password()));
        for (org.springframework.samples.petclinic.vets.model.Specialty specialty : saved.getSpecialties()) {
            response.addSpecialties(toProtoSpecialty(specialty));
        }
        CreateVetResponse result = response.build();
        log.info("[response from vets-service] gRPC CreateVet: veterinarian registered id={}, username={}",
            saved.getId(), registered.username());
        responseObserver.onNext(result);
        responseObserver.onCompleted();
    }

    private <T> void validate(T target) {
        Set<ConstraintViolation<T>> violations = validator.validate(target);
        if (!violations.isEmpty()) {
            throw new ConstraintViolationException(violations);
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

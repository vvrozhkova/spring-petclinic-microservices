package org.springframework.samples.petclinic.customers.grpc;

import io.grpc.stub.StreamObserver;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.grpc.server.service.GrpcService;
import org.springframework.samples.petclinic.customers.model.Owner;
import org.springframework.samples.petclinic.customers.model.Pet;
import org.springframework.samples.petclinic.customers.model.PetType;
import org.springframework.samples.petclinic.customers.service.OwnerService;
import org.springframework.samples.petclinic.customers.service.PetService;
import org.springframework.samples.petclinic.customers.web.OwnerRequest;
import org.springframework.samples.petclinic.customers.web.PetRequest;
import org.springframework.samples.petclinic.customers.web.ResourceNotFoundException;
import org.springframework.samples.petclinic.grpc.customers.AddPetRequest;
import org.springframework.samples.petclinic.grpc.customers.CreateOwnerRequest;
import org.springframework.samples.petclinic.grpc.customers.CustomersServiceGrpc;
import org.springframework.samples.petclinic.grpc.customers.GetOwnerRequest;
import org.springframework.samples.petclinic.grpc.customers.ListOwnersRequest;
import org.springframework.samples.petclinic.grpc.customers.ListOwnersResponse;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.Date;
import java.util.Optional;
import java.util.Set;

@GrpcService
@org.springframework.stereotype.Service
@ConditionalOnProperty(name = "petclinic.grpc.enabled", havingValue = "true")
public class CustomersGrpcService extends CustomersServiceGrpc.CustomersServiceImplBase {

    private static final Logger log = LoggerFactory.getLogger(CustomersGrpcService.class);

    private final OwnerService ownerService;
    private final PetService petService;
    private final Validator validator;

    public CustomersGrpcService(OwnerService ownerService, PetService petService, Validator validator) {
        this.ownerService = ownerService;
        this.petService = petService;
        this.validator = validator;
    }

    @Override
    public void getOwner(GetOwnerRequest request, StreamObserver<org.springframework.samples.petclinic.grpc.customers.Owner> responseObserver) {
        int ownerId = request.getOwnerId();
        log.info("[request from api-gateway to customers-service] gRPC GetOwner: finding owner {}", ownerId);
        if (ownerId < 1) {
            throw new IllegalArgumentException("ownerId must be at least 1");
        }
        Optional<Owner> owner = ownerService.findOwner(ownerId);
        if (owner.isEmpty()) {
            throw new ResourceNotFoundException("Owner " + ownerId + " not found");
        }
        org.springframework.samples.petclinic.grpc.customers.Owner response = toProtoOwner(owner.get());
        log.info("[response from customers-service to api-gateway] gRPC GetOwner: owner found {}", response);
        responseObserver.onNext(response);
        responseObserver.onCompleted();
    }

    @Override
    public void listOwners(ListOwnersRequest request, StreamObserver<ListOwnersResponse> responseObserver) {
        log.info("[request from genai-service to customers-service] gRPC ListOwners: listing owners");
        ListOwnersResponse.Builder response = ListOwnersResponse.newBuilder();
        for (Owner owner : ownerService.findAll()) {
            response.addOwners(toProtoOwner(owner));
        }
        ListOwnersResponse result = response.build();
        log.info("[response from customers-service to genai-service] gRPC ListOwners: owners listed {}", result);
        responseObserver.onNext(result);
        responseObserver.onCompleted();
    }

    @Override
    public void createOwner(CreateOwnerRequest request, StreamObserver<org.springframework.samples.petclinic.grpc.customers.Owner> responseObserver) {
        OwnerRequest ownerRequest = new OwnerRequest(
            request.getFirstName(),
            request.getLastName(),
            request.getAddress(),
            request.getCity(),
            request.getTelephone());
        validate(ownerRequest);
        log.info("[request from genai-service to customers-service] gRPC CreateOwner: creating owner {}", ownerRequest);
        org.springframework.samples.petclinic.grpc.customers.Owner response = toProtoOwner(ownerService.createOwner(ownerRequest));
        log.info("[response from customers-service to genai-service] gRPC CreateOwner: owner created {}", response);
        responseObserver.onNext(response);
        responseObserver.onCompleted();
    }

    @Override
    public void addPet(AddPetRequest request, StreamObserver<org.springframework.samples.petclinic.grpc.customers.Pet> responseObserver) {
        if (request.getOwnerId() < 1) {
            throw new IllegalArgumentException("ownerId must be at least 1");
        }
        PetRequest petRequest = new PetRequest(
            parseBirthDate(request.getBirthDate()),
            request.getName(),
            request.getTypeId());
        validate(petRequest);
        log.info("[request from genai-service to customers-service] gRPC AddPet: creating pet for owner {}: {}", request.getOwnerId(), petRequest);
        Pet saved = petService.addPet(request.getOwnerId(), petRequest);
        org.springframework.samples.petclinic.grpc.customers.Pet response = toProtoPet(saved);
        log.info("[response from customers-service to genai-service] gRPC AddPet: pet created {}", response);
        responseObserver.onNext(response);
        responseObserver.onCompleted();
    }

    private <T> void validate(T target) {
        Set<ConstraintViolation<T>> violations = validator.validate(target);
        if (!violations.isEmpty()) {
            throw new ConstraintViolationException(violations);
        }
    }

    private org.springframework.samples.petclinic.grpc.customers.Owner toProtoOwner(Owner owner) {
        org.springframework.samples.petclinic.grpc.customers.Owner.Builder builder =
            org.springframework.samples.petclinic.grpc.customers.Owner.newBuilder()
                .setId(owner.getId() == null ? 0 : owner.getId())
                .setFirstName(nullToEmpty(owner.getFirstName()))
                .setLastName(nullToEmpty(owner.getLastName()))
                .setAddress(nullToEmpty(owner.getAddress()))
                .setCity(nullToEmpty(owner.getCity()))
                .setTelephone(nullToEmpty(owner.getTelephone()));
        for (Pet pet : owner.getPets()) {
            builder.addPets(toProtoPet(pet));
        }
        return builder.build();
    }

    private org.springframework.samples.petclinic.grpc.customers.Pet toProtoPet(Pet pet) {
        org.springframework.samples.petclinic.grpc.customers.Pet.Builder builder =
            org.springframework.samples.petclinic.grpc.customers.Pet.newBuilder()
                .setId(pet.getId() == null ? 0 : pet.getId())
                .setName(nullToEmpty(pet.getName()))
                .setBirthDate(formatBirthDate(pet.getBirthDate()));
        if (pet.getType() != null) {
            builder.setType(toProtoPetType(pet.getType()));
        }
        return builder.build();
    }

    private org.springframework.samples.petclinic.grpc.customers.PetType toProtoPetType(PetType type) {
        return org.springframework.samples.petclinic.grpc.customers.PetType.newBuilder()
            .setId(type.getId() == null ? 0 : type.getId())
            .setName(nullToEmpty(type.getName()))
            .build();
    }

    private static String formatBirthDate(Date birthDate) {
        if (birthDate == null) {
            return "";
        }
        return toLocalDate(birthDate).toString();
    }

    private static LocalDate toLocalDate(Date date) {
        if (date instanceof java.sql.Date sqlDate) {
            return sqlDate.toLocalDate();
        }
        return date.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
    }

    private static Date parseBirthDate(String birthDate) {
        if (birthDate == null || birthDate.isBlank()) {
            return null;
        }
        try {
            return Date.from(LocalDate.parse(birthDate).atStartOfDay(ZoneId.systemDefault()).toInstant());
        } catch (DateTimeParseException ignored) {
            // Try ISO instant format next
        }
        try {
            return Date.from(Instant.parse(birthDate));
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("Invalid birthDate: " + birthDate);
        }
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}

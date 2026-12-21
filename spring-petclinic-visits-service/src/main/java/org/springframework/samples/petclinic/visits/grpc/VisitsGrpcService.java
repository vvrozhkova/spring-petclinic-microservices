package org.springframework.samples.petclinic.visits.grpc;

import io.grpc.stub.StreamObserver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.grpc.server.service.GrpcService;
import org.springframework.samples.petclinic.grpc.visits.ListVisitsForPetsRequest;
import org.springframework.samples.petclinic.grpc.visits.ListVisitsForPetsResponse;
import org.springframework.samples.petclinic.grpc.visits.Visit;
import org.springframework.samples.petclinic.grpc.visits.VisitsServiceGrpc;
import org.springframework.samples.petclinic.visits.model.VisitRepository;
import org.springframework.stereotype.Service;

import java.time.ZoneId;
import java.util.Date;
import java.util.List;

@GrpcService
@Service
@ConditionalOnProperty(name = "petclinic.grpc.enabled", havingValue = "true")
public class VisitsGrpcService extends VisitsServiceGrpc.VisitsServiceImplBase {

    private static final Logger log = LoggerFactory.getLogger(VisitsGrpcService.class);

    private final VisitRepository visitRepository;

    public VisitsGrpcService(VisitRepository visitRepository) {
        this.visitRepository = visitRepository;
    }

    @Override
    public void listVisitsForPets(ListVisitsForPetsRequest request, StreamObserver<ListVisitsForPetsResponse> responseObserver) {
        List<Integer> petIds = request.getPetIdsList();
        log.info("[request from api-gateway to visits-service] gRPC ListVisitsForPets: listing visits for pets {}", petIds);
        try {
            List<org.springframework.samples.petclinic.visits.model.Visit> visits = petIds.isEmpty()
                ? List.of()
                : visitRepository.findByPetIdIn(petIds);
            ListVisitsForPetsResponse.Builder response = ListVisitsForPetsResponse.newBuilder();
            for (org.springframework.samples.petclinic.visits.model.Visit visit : visits) {
                response.addVisits(toProtoVisit(visit));
            }
            ListVisitsForPetsResponse result = response.build();
            log.info("[response from visits-service to api-gateway] gRPC ListVisitsForPets: visits listed {}", result);
            responseObserver.onNext(result);
            responseObserver.onCompleted();
        } catch (RuntimeException ex) {
            log.warn("[response from visits-service to api-gateway] gRPC ListVisitsForPets: error - {}",
                ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName());
            throw ex;
        }
    }

    private static Visit toProtoVisit(org.springframework.samples.petclinic.visits.model.Visit visit) {
        return Visit.newBuilder()
            .setId(visit.getId() == null ? 0 : visit.getId())
            .setPetId(visit.getPetId())
            .setDate(formatDate(visit.getDate()))
            .setDescription(visit.getDescription() == null ? "" : visit.getDescription())
            .build();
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
}

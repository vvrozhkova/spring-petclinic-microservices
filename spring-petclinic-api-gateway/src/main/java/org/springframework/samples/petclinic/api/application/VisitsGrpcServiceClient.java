package org.springframework.samples.petclinic.api.application;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.grpc.client.GrpcChannelFactory;
import org.springframework.samples.petclinic.api.dto.VisitDetails;
import org.springframework.samples.petclinic.api.dto.Visits;
import org.springframework.samples.petclinic.grpc.visits.ListVisitsForPetsRequest;
import org.springframework.samples.petclinic.grpc.visits.ListVisitsForPetsResponse;
import org.springframework.samples.petclinic.grpc.visits.VisitsServiceGrpc;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.List;

@Component
@ConditionalOnProperty(name = "petclinic.grpc.enabled", havingValue = "true")
public class VisitsGrpcServiceClient implements VisitsServiceClient {

    private final VisitsServiceGrpc.VisitsServiceStub stub;

    public VisitsGrpcServiceClient(GrpcChannelFactory channelFactory) {
        this.stub = VisitsServiceGrpc.newStub(channelFactory.createChannel("visits"));
    }

    @Override
    public Mono<Visits> getVisitsForPets(final List<Integer> petIds) {
        ListVisitsForPetsRequest request = ListVisitsForPetsRequest.newBuilder()
            .addAllPetIds(petIds)
            .build();
        return GrpcMono.<ListVisitsForPetsResponse>from(observer -> stub.listVisitsForPets(request, observer))
            .map(VisitsGrpcServiceClient::toVisits);
    }

    private static Visits toVisits(ListVisitsForPetsResponse response) {
        List<VisitDetails> items = response.getVisitsList().stream()
            .map(visit -> new VisitDetails(
                visit.getId(),
                visit.getPetId(),
                visit.getDate(),
                visit.getDescription().isEmpty() ? null : visit.getDescription()))
            .toList();
        return new Visits(items);
    }
}

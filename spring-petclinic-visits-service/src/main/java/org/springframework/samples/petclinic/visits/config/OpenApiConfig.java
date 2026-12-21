package org.springframework.samples.petclinic.visits.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI visitsServiceOpenApi() {
        return new OpenAPI()
            .info(new Info()
                .title("PetClinic Visits Service API")
                .version("4.2.0")
                .description("""
                    Visits service of Spring PetClinic: records and queries clinic visits for pets.

                    Through the API Gateway the endpoints are exposed under `/api/visit` (for example, `GET /api/visit/owners/1/pets/2/visits`).

                    Creating a visit stores it and emits a `VisitCreated` domain event to Kafka topic `petclinic.visits` through a transactional outbox.

                    Visit dates are serialized in the `yyyy-MM-dd` format. If `date` is omitted when creating a visit, the current date is used.
                    """));
    }
}

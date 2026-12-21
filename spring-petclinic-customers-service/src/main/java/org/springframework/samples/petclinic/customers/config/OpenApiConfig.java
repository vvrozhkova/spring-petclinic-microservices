package org.springframework.samples.petclinic.customers.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI customersServiceOpenApi() {
        return new OpenAPI()
            .info(new Info()
                .title("PetClinic Customers Service API")
                .version("4.2.0")
                .description("""
                    Customers service of Spring PetClinic: manages pet owners, their pets, and reference pet types.

                    Through the API Gateway all endpoints are exposed under `/api/customer` (for example, `GET /api/customer/owners`).

                    Creating owners and pets emits `OwnerCreated` and `PetCreated` domain events to Kafka topics `petclinic.owners` and `petclinic.pets` through a transactional outbox. Update and lookup operations do not emit events.

                    Dates use the `yyyy-MM-dd` format.
                    """));
    }
}

package org.springframework.samples.petclinic.vets.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI vetsServiceOpenApi() {
        return new OpenAPI()
            .info(new Info()
                .title("PetClinic Vets Service API")
                .version("4.2.0")
                .description("""
                    Vets service of Spring PetClinic: exposes the read-only catalog of veterinarians and their specialties.

                    Through the API Gateway the endpoints are exposed under `/api/vet` (for example, `GET /api/vet/vets`).

                    Vet data is cached; the catalog is seeded from the database schema and is not modified through this API.
                    """));
    }
}

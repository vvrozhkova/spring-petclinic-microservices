package org.springframework.samples.petclinic.api.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI apiGatewayOpenApi() {
        return new OpenAPI()
            .info(new Info()
                .title("PetClinic API Gateway")
                .version("4.2.0")
                .description("""
                    API Gateway of Spring PetClinic: a Spring Cloud Gateway (WebFlux) entry point that serves the Vue.js frontend and routes requests to backend microservices.

                    ## Gateway routes
                    Each route strips the first two path segments (`/api/<service>`) before forwarding to the target service:
                    - `/api/customer/**` -> `customers-service`
                    - `/api/vet/**` -> `vets-service`
                    - `/api/visit/**` -> `visits-service`
                    - `/api/appointment/**` -> `appointments-service`
                    - `/api/notification/**` -> `notifications-service`
                    - `/api/genai/**` -> `genai-service`
                    - `/api/realtime/**` -> `realtime-gateway-service` (WebSocket upgrade at `/api/realtime/ws`)

                    HTTP routes use Resilience4j circuit breakers with a fallback to `/fallback` (HTTP 503 Service Unavailable when a backend is unavailable). `POST` requests to the HTTP routes are retried once on `503 Service Unavailable`.

                    ## Service documentation
                    Every backend service publishes its own OpenAPI document at `/v3/api-docs`, Swagger UI at `/swagger-ui.html` and Scalar at `/scalar` on its own port. This document describes the gateway-specific endpoints only: the aggregated owner details endpoint and the fallback endpoint. For full request/response schemas of routed APIs, refer to the corresponding service documentation.
                    """));
    }
}

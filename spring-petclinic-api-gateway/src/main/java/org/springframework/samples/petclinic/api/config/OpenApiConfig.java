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
                .title("API Gateway PetClinic")
                .version("4.2.0")
                .description("""
                    API Gateway Spring PetClinic: точка входа на Spring Cloud Gateway (WebFlux), которая раздаёт фронтенд на Vue.js и маршрутизирует запросы к backend-микросервисам.

                    ## Маршруты шлюза
                    Каждый маршрут удаляет первые два сегмента пути (`/api/<service>`) перед перенаправлением в целевой сервис:
                    - `/api/customer/**` -> `customers-service`
                    - `/api/vet/**` -> `vets-service`
                    - `/api/visit/**` -> `visits-service`
                    - `/api/appointment/**` -> `appointments-service`
                    - `/api/notification/**` -> `notifications-service`
                    - `/api/genai/**` -> `genai-service`
                    - `/api/realtime/**` -> `realtime-gateway-service` (WebSocket-обновление по пути `/api/realtime/ws`)

                    HTTP-маршруты используют circuit breaker Resilience4j с fallback на `/fallback` (HTTP 503 Service Unavailable, если backend недоступен). Для `POST`-запросов к HTTP-маршрутам выполняется одна повторная попытка при `503 Service Unavailable`.

                    ## Документация сервисов
                    Единая страница навигации по документации REST и gRPC: `/docs`.

                    Каждый backend-сервис публикует собственный OpenAPI-документ по пути `/v3/api-docs`, Swagger UI по пути `/swagger-ui.html` и Scalar по пути `/scalar` на своём порту. Этот документ описывает только эндпоинты шлюза: агрегированный эндпоинт данных владельца и fallback. Полные схемы запросов и ответов маршрутизируемых API смотрите в документации соответствующего сервиса.
                    """));
    }
}

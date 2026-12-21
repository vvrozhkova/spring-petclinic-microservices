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
                .title("PetClinic: API сервиса визитов")
                .version("4.2.0")
                .description("""
                    Сервис визитов Spring PetClinic: сохраняет и предоставляет визиты питомцев в клинику.

                    Через API Gateway эндпоинты доступны под `/api/visit` (например, `GET /api/visit/owners/1/pets/2/visits`).

                    Создание визита сохраняет его и отправляет доменное событие `VisitCreated` в топик Kafka `petclinic.visits` через transactional outbox.

                    Даты визитов сериализуются в формате `yyyy-MM-dd`. Если при создании визита поле `date` не указано, используется текущая дата.
                    """));
    }
}

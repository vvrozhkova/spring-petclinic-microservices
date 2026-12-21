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
                .title("PetClinic: API сервиса ветеринаров")
                .version("4.2.0")
                .description("""
                    Сервис ветеринаров Spring PetClinic: предоставляет справочник ветеринаров и их специализаций только для чтения.

                    Через API Gateway эндпоинты доступны под `/api/vet` (например, `GET /api/vet/vets`).

                    Данные ветеринаров кэшируются; справочник заполняется из схемы базы данных и через этот API не изменяется.
                    """));
    }
}

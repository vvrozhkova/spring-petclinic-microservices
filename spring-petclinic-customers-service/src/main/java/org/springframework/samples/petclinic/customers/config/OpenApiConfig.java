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
                .title("PetClinic: API сервиса клиентов")
                .version("4.2.0")
                .description("""
                    Сервис клиентов Spring PetClinic: управляет владельцами питомцев, их питомцами и справочником типов питомцев.

                    Через API Gateway все эндпоинты доступны под `/api/customer` (например, `GET /api/customer/owners`).

                    Создание владельцев и питомцев отправляет доменные события `OwnerCreated` и `PetCreated` в топики Kafka `petclinic.owners` и `petclinic.pets` через transactional outbox. Операции обновления и чтения события не порождают.

                    Даты используются в формате `yyyy-MM-dd`.
                    """));
    }
}

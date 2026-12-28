package org.springframework.samples.petclinic.customers.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    private static final String BEARER_SCHEME = "bearerAuth";

    @Bean
    public OpenAPI customersServiceOpenApi() {
        return new OpenAPI()
            .info(new Info()
                .title("PetClinic: API сервиса клиентов")
                .version("4.2.0")
                .description("""
                    Сервис клиентов Spring PetClinic: управляет владельцами питомцев, их питомцами и справочником типов питомцев.

                    Через API Gateway все эндпоинты доступны под `/api/customer` (например, `GET /api/customer/owners`).

                    ## Авторизация и роли
                    Все бизнес-эндпоинты требуют bearer-токен в заголовке `Authorization: Bearer <token>` (в Swagger UI и Scalar нажмите **Authorize** и используйте схему `bearerAuth`). Токен выдаёт `POST /api/vet/auth/login` через API Gateway (напрямую в `vets-service`: `POST /auth/login`). Токен подписан HMAC-SHA256 и действует `petclinic.auth.token-ttl-minutes` минут (по умолчанию 480).

                    Роли и доступ:
                    - `GET`/`HEAD` (чтение владельцев, питомцев и типов питомцев) — любой аутентифицированный пользователь (`ADMIN` или `VET`);
                    - `POST`/`PUT`/`DELETE`/`PATCH` (создание и изменение владельцев и питомцев) — **только `ADMIN`**. Ветеринар получает `403 Forbidden`.

                    Без токена или с недействительным/просроченным токеном возвращается `401 Unauthorized` с телом `{"error":"unauthorized","message":"Authentication required."}`. При недостатке прав — `403 Forbidden` с телом `{"error":"forbidden","message":"You do not have permission to perform this action."}`. Публичные пути без токена: `/actuator/**`, `/v3/api-docs/**`, `/swagger-ui/**`, `/scalar/**`, `/docs`, `/error`.

                    ## События и форматы
                    Создание владельцев и питомцев отправляет доменные события `OwnerCreated` и `PetCreated` в топики Kafka `petclinic.owners` и `petclinic.pets` через transactional outbox. Операции обновления и чтения события не порождают.

                    Даты используются в формате `yyyy-MM-dd`.
                    """))
            .addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME))
            .components(new Components()
                .addSecuritySchemes(BEARER_SCHEME, new SecurityScheme()
                    .type(SecurityScheme.Type.HTTP)
                    .scheme("bearer")
                    .bearerFormat("PetClinic token")
                    .description("Bearer-токен из ответа POST /api/vet/auth/login (напрямую в vets-service: POST /auth/login).")));
    }
}

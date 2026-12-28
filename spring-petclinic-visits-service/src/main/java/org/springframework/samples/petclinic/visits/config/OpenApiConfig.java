package org.springframework.samples.petclinic.visits.config;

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
    public OpenAPI visitsServiceOpenApi() {
        return new OpenAPI()
            .info(new Info()
                .title("PetClinic: API сервиса визитов")
                .version("4.2.0")
                .description("""
                    Сервис визитов Spring PetClinic: сохраняет и предоставляет визиты питомцев в клинику.

                    Через API Gateway эндпоинты доступны под `/api/visit` (например, `GET /api/visit/owners/1/pets/2/visits`).

                    ## Авторизация и роли
                    Все бизнес-эндпоинты сервиса требуют bearer-токен в заголовке `Authorization: Bearer <token>` (в Swagger UI и Scalar нажмите **Authorize** и используйте схему `bearerAuth`). Токен выдаёт `POST /api/vet/auth/login` через API Gateway (напрямую в `vets-service`: `POST /auth/login`). Токен подписан HMAC-SHA256 и действует `petclinic.auth.token-ttl-minutes` минут (по умолчанию 480).

                    Доступ к визитам разрешён любому аутентифицированному пользователю независимо от роли (`ADMIN` или `VET`); разграничение по ветеринарам для визитов не применяется. Без токена или с недействительным/просроченным токеном возвращается `401 Unauthorized` с телом `{"error":"unauthorized","message":"Authentication required."}`. Публичные пути без токена: `/actuator/**`, `/v3/api-docs/**`, `/swagger-ui/**`, `/scalar/**`, `/docs`, `/error`.

                    ## События и форматы
                    Создание визита сохраняет его и отправляет доменное событие `VisitCreated` в топик Kafka `petclinic.visits` через transactional outbox.

                    Даты визитов сериализуются в формате `yyyy-MM-dd`. Если при создании визита поле `date` не указано, используется текущая дата.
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

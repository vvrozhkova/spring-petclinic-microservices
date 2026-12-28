package org.springframework.samples.petclinic.notifications.config;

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
    public OpenAPI notificationsServiceOpenApi() {
        return new OpenAPI()
            .info(new Info()
                .title("PetClinic: API сервиса уведомлений")
                .version("4.2.0")
                .description("""
                    Сервис уведомлений Spring PetClinic: хранит ленту уведомлений и счётчик непрочитанных на базе Redis.

                    Через API Gateway эндпоинты доступны под `/api/notification` (например, `GET /api/notification/notifications`).

                    ## Авторизация и роли
                    Все эндпоинты требуют bearer-токен в заголовке `Authorization: Bearer <token>` (в Swagger UI и Scalar нажмите **Authorize** и используйте схему `bearerAuth`). Токен выдаёт `POST /api/vet/auth/login` через API Gateway (напрямую в `vets-service`: `POST /auth/login`). Токен подписан HMAC-SHA256 и действует `petclinic.auth.token-ttl-minutes` минут (по умолчанию 480).

                    Скоуп уведомлений определяется ролью и `vetId` из токена:
                    - `VET` видит, читает и отмечает прочитанными только уведомления своего скоупа (`notifications:vet:{vetId}:items` и `notifications:vet:{vetId}:unread-count`);
                    - `ADMIN` работает с общей лентой (`notifications:items` и `notifications:unread-count`).

                    Скоуп нельзя изменить параметрами запроса. Без токена или с недействительным/просроченным токеном возвращается `401 Unauthorized` с телом `{"error":"unauthorized","message":"Authentication required."}`. Публичные пути без токена: `/actuator/**`, `/v3/api-docs/**`, `/swagger-ui/**`, `/scalar/**`, `/docs`, `/error`.

                    ## События и лимиты
                    Сервис читает события Kafka `OwnerCreated`, `PetCreated`, `VisitCreated`, `AppointmentBooked` и `AppointmentCancelled` и преобразует их в уведомления типов `OWNER_CREATED`, `PET_CREATED`, `VISIT_CREATED`, `APPOINTMENT_BOOKED` и `APPOINTMENT_CANCELLED`. Напоминания о записях создают уведомления `APPOINTMENT_REMINDER` за `petclinic.notifications.reminder-lead-minutes` (по умолчанию 30) минут до записи.

                    Лента хранит не более `petclinic.notifications.max-items` (по умолчанию 200) последних элементов, дедуплицирует события в течение `petclinic.notifications.dedupe-ttl-hours` (по умолчанию 24) часов и ограничивает частоту событий каждого типа в минуту (`petclinic.notifications.rate-limit-per-minute`, по умолчанию 60).

                    Отметка неизвестного уведомления прочитанным ничего не делает и всё равно возвращает 204 No Content.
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

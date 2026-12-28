package org.springframework.samples.petclinic.appointments.config;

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
    public OpenAPI appointmentsServiceOpenApi() {
        return new OpenAPI()
            .info(new Info()
                .title("PetClinic: API сервиса записей")
                .version("4.2.0")
                .description("""
                    Сервис записей Spring PetClinic: бронирует и отменяет визиты к ветеринарам через схему временной брони слота.

                    Через API Gateway эндпоинты доступны под `/api/appointment` (например, `GET /api/appointment/appointments?vetId=1&date=2026-12-21`).

                    ## Авторизация и роли
                    Все бизнес-эндпоинты требуют bearer-токен в заголовке `Authorization: Bearer <token>` (в Swagger UI и Scalar нажмите **Authorize** и используйте схему `bearerAuth`). Токен выдаёт `POST /api/vet/auth/login` через API Gateway (напрямую в `vets-service`: `POST /auth/login`). Токен подписан HMAC-SHA256 и действует `petclinic.auth.token-ttl-minutes` минут (по умолчанию 480).

                    Роли и владение расписанием:
                    - `GET /appointments` и `GET /appointments/{appointmentId}` — любой аутентифицированный пользователь (`ADMIN` или `VET`);
                    - `POST /appointments/holds`, `POST /appointments` и `DELETE /appointments/{appointmentId}` — `ADMIN` может управлять расписанием любого ветеринара; ветеринар (`VET`) может бронировать, подтверждать и отменять записи **только в своём расписании** (`vetId` из токена должен совпадать с `vetId` слота/брони/записи). При попытке управлять чужим расписанием возвращается `403 Forbidden` с сообщением `Veterinarians may only manage appointments in their own schedule`.

                    Без токена или с недействительным/просроченным токеном возвращается `401 Unauthorized` с телом `{"error":"unauthorized","message":"Authentication required."}`. Публичные пути без токена: `/actuator/**`, `/v3/api-docs/**`, `/swagger-ui/**`, `/scalar/**`, `/docs`, `/error`.

                    ## Бронирование и события
                    Бронирование состоит из двух шагов:
                    1. `POST /appointments/holds` резервирует слот `(vetId, date, time)` в Redis на ограниченное время (`petclinic.appointments.hold-ttl-seconds`, по умолчанию 300 секунд).
                    2. `POST /appointments` подтверждает бронь и создаёт запись. Если бронь отсутствует или истекла, сервис отвечает 410 Gone; если слот уже занят — 409 Conflict.

                    Расписания ветеринаров (`GET /appointments`) содержат только записи со статусом `BOOKED`, упорядоченные по времени, и кэшируются на `petclinic.appointments.schedule-cache-ttl-seconds` (по умолчанию 60 секунд).

                    Подтверждение и отмена записей отправляют события `AppointmentBooked` и `AppointmentCancelled` в топик Kafka `petclinic.appointments` через transactional outbox. Даты используются в формате `yyyy-MM-dd`, время — в формате `HH:mm`.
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

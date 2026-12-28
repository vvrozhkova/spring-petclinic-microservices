package org.springframework.samples.petclinic.api.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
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

                    ## Авторизация и роли
                    Вход выполняется через публичный `POST /api/vet/auth/login` (проксируется в `vets-service` как `POST /auth/login`). В ответе возвращаются bearer-токен (`token`), логин, роль (`ADMIN` или `VET`), `vetId` (только для ветеринара), имя и фамилия. Токен подписан HMAC-SHA256 и действует `petclinic.auth.token-ttl-minutes` минут (по умолчанию 480); секрет задаётся `PETCLINIC_JWT_SECRET` и должен совпадать во всех сервисах.

                    Шлюз проверяет токен для **всех** запросов `/api/**`, кроме публичного `POST /api/vet/auth/login`, и передаёт заголовок `Authorization` дальше в сервис. Для WebSocket-маршрута `/api/realtime/**` токен можно передать как в заголовке `Authorization: Bearer <token>`, так и в query-параметре `?token=<token>` — шлюз переносит его в заголовок `Authorization` перед проксированием. Для браузерного `WebSocket` API query-параметр является основным способом передачи токена.

                    Публичные пути без токена: статические файлы фронтенда, `/docs`, `/v3/api-docs/**`, `/swagger-ui/**`, `/scalar/**`, `/actuator/**`, `/error`, а также сам fallback `/fallback` (внутренний forward circuit breaker; не предназначен для прямых внешних вызовов).

                    Без токена, с недействительным или просроченным токеном шлюз отвечает `401 Unauthorized` в формате `{"error":"unauthorized","message":"Authentication required."}`. Шлюз проверяет только подпись и срок действия токена; ограничения по ролям `ADMIN`/`VET` применяют нижележащие сервисы (в `vets-service`: изменение справочника — только `ADMIN`; в `customers-service`: создание и изменение владельцев и питомцев — только `ADMIN`; в `appointments-service`: ветеринар управляет только своим расписанием; в `notifications-service`: ветеринар видит только уведомления своего скоупа).

                    ## Документация сервисов
                    Единая страница навигации по документации REST и gRPC с инструкцией по авторизации: `/docs`.

                    Каждый backend-сервис публикует собственный OpenAPI-документ по пути `/v3/api-docs`, Swagger UI по пути `/swagger-ui.html` и Scalar по пути `/scalar` на своём порту. Этот документ описывает только эндпоинты шлюза: агрегированный эндпоинт данных владельца и fallback. Полные схемы запросов и ответов маршрутизируемых API смотрите в документации соответствующего сервиса. В Swagger UI и Scalar нажмите **Authorize** и укажите bearer-токен в схеме `bearerAuth`.
                    """))
            .components(new Components()
                .addSecuritySchemes("bearerAuth", new SecurityScheme()
                    .type(SecurityScheme.Type.HTTP)
                    .scheme("bearer")
                    .bearerFormat("PetClinic token")
                    .description("Bearer-токен из ответа POST /api/vet/auth/login. Передавайте в заголовке Authorization: Bearer <token>.")));
    }
}

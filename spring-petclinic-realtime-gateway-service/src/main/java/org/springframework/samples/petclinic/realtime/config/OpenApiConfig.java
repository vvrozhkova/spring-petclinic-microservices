package org.springframework.samples.petclinic.realtime.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    private static final String BEARER_SCHEME = "bearerAuth";

    @Bean
    public OpenAPI realtimeGatewayServiceOpenApi() {
        return new OpenAPI()
            .info(new Info()
                .title("PetClinic: API сервиса realtime-шлюза")
                .version("4.2.0")
                .description("""
                    Realtime Gateway Service Spring PetClinic: доставляет клиентам изменения расписания ветеринаров в реальном времени по WebSocket. У сервиса нет REST-эндпоинтов; его единственный протокольный эндпоинт — `/ws`, доступный через API Gateway как `ws://<gateway-host>/api/realtime/ws`.

                    ## Авторизация
                    WebSocket-соединение требует bearer-токен. Токен выдаёт `POST /api/vet/auth/login` через API Gateway (напрямую в `vets-service`: `POST /auth/login`). Через API Gateway подключение выполняется по адресу `ws://<host>/api/realtime/ws?token=<token>` (или `wss://` для HTTPS): шлюз проверяет токен для всех `/api/**` и переносит query-параметр `token` в заголовок `Authorization` перед проксированием. При прямом подключении к `realtime-gateway-service` (порт 8087) токен можно передать в заголовке `Authorization: Bearer <token>` или в query-параметре `?token=<token>`.

                    Если токен отсутствует или недействителен, API Gateway отвечает `401 Unauthorized` (JSON) до установления WebSocket-соединения; прямой handshake в сервисе также возвращает `401 Unauthorized`, а сессия без аутентифицированного принципала закрывается с кодом `POLICY_VIOLATION` (1008) и причиной `Authentication required`. Любой аутентифицированный пользователь (`ADMIN` или `VET`) может открыть соединение и подписаться на расписание любого ветеринара; дополнительных ролевых ограничений на подписки нет. Токен подписан HMAC-SHA256 и действует `petclinic.auth.token-ttl-minutes` минут (по умолчанию 480).

                    Публичные пути без токена: `/actuator/**`, `/v3/api-docs/**`, `/swagger-ui/**`, `/scalar/**`, `/docs`, `/error`.

                    ## Команды клиента к серверу (текстовые JSON-кадры)
                    - `{"type":"ping"}` — ответ `{"type":"pong"}`.
                    - `{"type":"subscribe","vetId":1,"date":"2026-12-21"}` — подписывает соединение на изменения расписания ветеринара на указанную дату и возвращает `{"type":"subscribed","vetId":1,"date":"2026-12-21"}`.
                    - `{"type":"unsubscribe","vetId":1,"date":"2026-12-21"}` — удаляет подписку и возвращает `{"type":"unsubscribed","vetId":1,"date":"2026-12-21"}`.

                    Поле `type` обязательно. Для `subscribe` и `unsubscribe` поле `vetId` должно быть положительным целым числом, а `date` — корректной датой ISO-8601 (`yyyy-MM-dd`). Одно соединение может держать не более `petclinic.realtime.max-subscriptions-per-session` (по умолчанию 10) активных подписок.

                    ## Обновления расписания от сервера клиенту
                    События записей из Kafka публикуются через канал Redis pub/sub `petclinic:realtime:schedule` (настраивается свойством `petclinic.realtime.channel`) и доставляются подписанным соединениям в виде:
                    `{"type":"schedule-changed","eventId":"...","eventType":"AppointmentBooked","vetId":1,"date":"2026-12-21","appointmentId":42,"time":"10:30","occurredAt":"2026-12-21T09:15:00Z"}`

                    ## Ошибки
                    Некорректные команды и неудачные подписки возвращают:
                    `{"type":"error","code":"...","message":"..."}`
                    с кодами ошибок `invalid_message`, `unknown_type`, `invalid_subscription`, `subscription_limit` или `unauthorized`.

                    Разрешённые источники WebSocket (origins) задаются свойством `petclinic.realtime.allowed-origin-patterns` (по умолчанию `*`).
                    """))
            .addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME))
            .components(new Components()
                .addSecuritySchemes(BEARER_SCHEME, new SecurityScheme()
                    .type(SecurityScheme.Type.HTTP)
                    .scheme("bearer")
                    .bearerFormat("PetClinic token")
                    .description("Bearer-токен из ответа POST /api/vet/auth/login. Через API Gateway для WebSocket передаётся в query-параметре ?token=<token> и переносится шлюзом в заголовок Authorization; при прямом подключении к сервису можно использовать заголовок Authorization или query-параметр token.")));
    }

    @Bean
    public OpenApiCustomizer realtimeWebSocketOpenApiCustomizer() {
        return openApi -> openApi.path("/ws", new PathItem()
            .get(new Operation()
                .tags(List.of("WebSocket в реальном времени"))
                .summary("Открыть WebSocket-соединение для обновлений расписания")
                .description("""
                    Переводит соединение в WebSocket и начинает обмен текстовыми JSON-сообщениями. Полный протокол команд, подписок и push-сообщений описан в общем описании API.

                    Соединение требует bearer-токен. Через API Gateway используйте `ws://<host>/api/realtime/ws?token=<token>` (шлюз проверяет токен и проксирует его в заголовке `Authorization`). При прямом подключении к сервису передайте `Authorization: Bearer <token>` или `?token=<token>`. Без валидного токена handshake завершается `401 Unauthorized`, а неаутентифицированная сессия закрывается с кодом `POLICY_VIOLATION`. Роль (`ADMIN` или `VET`) не ограничивает подключение и выбор подписок.
                    """)
                .addParametersItem(new Parameter()
                    .name("token")
                    .in("query")
                    .required(false)
                    .description("Bearer-токен для браузерных WebSocket-клиентов, у которых нет возможности задать заголовок Authorization. API Gateway принимает этот параметр на `/api/realtime/ws` и передаёт токен в заголовке Authorization.")
                    .schema(new StringSchema()))
                .responses(new ApiResponses()
                    .addApiResponse("101", new ApiResponse()
                        .description("101 Switching Protocols: WebSocket-соединение установлено после успешной проверки bearer-токена."))
                    .addApiResponse("401", new ApiResponse()
                        .description("401 Unauthorized: токен отсутствует, недействителен или просрочен. Через API Gateway возвращается JSON `{\"error\":\"unauthorized\",\"message\":\"Authentication required.\"}`.")))));
    }
}

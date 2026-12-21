package org.springframework.samples.petclinic.realtime.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI realtimeGatewayServiceOpenApi() {
        return new OpenAPI()
            .info(new Info()
                .title("PetClinic: API сервиса realtime-шлюза")
                .version("4.2.0")
                .description("""
                    Realtime Gateway Service Spring PetClinic: доставляет клиентам изменения расписания ветеринаров в реальном времени по WebSocket. У сервиса нет REST-эндпоинтов; его единственный протокольный эндпоинт — `/ws`, доступный через API Gateway как `ws://<gateway-host>/api/realtime/ws`.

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
                    с кодами ошибок `invalid_message`, `unknown_type`, `invalid_subscription` или `subscription_limit`.

                    Разрешённые источники WebSocket (origins) задаются свойством `petclinic.realtime.allowed-origin-patterns` (по умолчанию `*`).
                    """));
    }

    @Bean
    public OpenApiCustomizer realtimeWebSocketOpenApiCustomizer() {
        return openApi -> openApi.path("/ws", new PathItem()
            .get(new Operation()
                .tags(List.of("WebSocket в реальном времени"))
                .summary("Открыть WebSocket-соединение для обновлений расписания")
                .description("""
                    Переводит соединение в WebSocket и начинает обмен текстовыми JSON-сообщениями. Полный протокол команд, подписок и push-сообщений описан в общем описании API.
                    """)
                .responses(new ApiResponses()
                    .addApiResponse("101", new ApiResponse()
                        .description("101 Switching Protocols: WebSocket-соединение установлено.")))));
    }
}

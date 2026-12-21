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
                .title("PetClinic Realtime Gateway Service API")
                .version("4.2.0")
                .description("""
                    Realtime Gateway Service of Spring PetClinic: pushes live veterinarian schedule changes to clients over WebSocket. The service has no REST endpoints; its only protocol endpoint is `/ws`, exposed through the API Gateway as `ws://<gateway-host>/api/realtime/ws`.

                    ## Client to server commands (JSON text frames)
                    - `{"type":"ping"}` replies with `{"type":"pong"}`.
                    - `{"type":"subscribe","vetId":1,"date":"2026-12-21"}` subscribes the connection to schedule changes for a vet and date and replies with `{"type":"subscribed","vetId":1,"date":"2026-12-21"}`.
                    - `{"type":"unsubscribe","vetId":1,"date":"2026-12-21"}` removes the subscription and replies with `{"type":"unsubscribed","vetId":1,"date":"2026-12-21"}`.

                    `type` is required. For `subscribe` and `unsubscribe`, `vetId` must be a positive integer and `date` a valid ISO-8601 date (`yyyy-MM-dd`). A connection may hold at most `petclinic.realtime.max-subscriptions-per-session` (default 10) active subscriptions.

                    ## Server to client schedule updates
                    Kafka appointment events are published through Redis pub/sub channel `petclinic:realtime:schedule` (configurable via `petclinic.realtime.channel`) and delivered to subscribed connections as:
                    `{"type":"schedule-changed","eventId":"...","eventType":"AppointmentBooked","vetId":1,"date":"2026-12-21","appointmentId":42,"time":"10:30","occurredAt":"2026-12-21T09:15:00Z"}`

                    ## Errors
                    Invalid commands and failed subscriptions return:
                    `{"type":"error","code":"...","message":"..."}`
                    with error codes `invalid_message`, `unknown_type`, `invalid_subscription` or `subscription_limit`.

                    Allowed WebSocket origins are configured by `petclinic.realtime.allowed-origin-patterns` (default `*`).
                    """));
    }

    @Bean
    public OpenApiCustomizer realtimeWebSocketOpenApiCustomizer() {
        return openApi -> openApi.path("/ws", new PathItem()
            .get(new Operation()
                .tags(List.of("Realtime WebSocket"))
                .summary("Open a WebSocket connection for schedule updates")
                .description("""
                    Upgrades the connection to WebSocket and starts exchanging JSON text messages. See the API description for the full command, subscription and push-message protocol.
                    """)
                .responses(new ApiResponses()
                    .addApiResponse("101", new ApiResponse()
                        .description("Switching Protocols: WebSocket connection established.")))));
    }
}

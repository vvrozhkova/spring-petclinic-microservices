package org.springframework.samples.petclinic.api.boundary.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.apache.hc.core5.http.HttpStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Шлюз", description = "Эндпоинты шлюза: агрегированные данные владельца и fallback circuit breaker")
public class FallbackController {

    private static final Logger log = LoggerFactory.getLogger(FallbackController.class);

    @RequestMapping(value = "/fallback", method = {
        RequestMethod.GET, RequestMethod.POST })
    @Operation(summary = "Fallback при недоступности сервиса",
        description = "Возвращает HTTP 503 Service Unavailable с текстовым сообщением. Вызывается по fallback URI circuit breaker шлюза, когда backend-сервис недоступен. "
            + "Путь `/fallback` находится вне `/api/**`, поэтому фильтр авторизации шлюза его не проверяет; эндпоинт предназначен только для внутреннего forward circuit breaker и не должен вызываться внешними клиентами напрямую.")
    @ApiResponses({
        @ApiResponse(responseCode = "503", description = "Backend-сервис недоступен",
            content = @Content(mediaType = "text/plain", schema = @Schema(type = "string",
                example = "The requested service is currently unavailable. Please try again later.")))
    })
    public ResponseEntity<String> fallback() {
        log.warn("Returning service unavailable fallback response");
        return ResponseEntity.status(HttpStatus.SC_SERVICE_UNAVAILABLE)
                .body("The requested service is currently unavailable. Please try again later.");
    }
}

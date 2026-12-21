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
@Tag(name = "Gateway", description = "Gateway-specific endpoints: aggregated owner details and circuit breaker fallback")
public class FallbackController {

    private static final Logger log = LoggerFactory.getLogger(FallbackController.class);

    @RequestMapping(value = "/fallback", method = {
        RequestMethod.GET, RequestMethod.POST })
    @Operation(summary = "Service unavailable fallback",
        description = "Returns HTTP 503 Service Unavailable with a plain-text message. Called by the gateway circuit breaker fallback URI when a backend service is unavailable.")
    @ApiResponses({
        @ApiResponse(responseCode = "503", description = "Backend service is unavailable",
            content = @Content(mediaType = "text/plain", schema = @Schema(type = "string",
                example = "The requested service is currently unavailable. Please try again later.")))
    })
    public ResponseEntity<String> fallback() {
        log.warn("Returning service unavailable fallback response");
        return ResponseEntity.status(HttpStatus.SC_SERVICE_UNAVAILABLE)
                .body("The requested service is currently unavailable. Please try again later.");
    }
}

package org.springframework.samples.petclinic.api;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ApiGatewayApplicationRouterTest {

    private final WebTestClient client = WebTestClient.bindToRouterFunction(
        new ApiGatewayApplication().routerFunction()).build();

    @Test
    void servesTheVueApplicationForHtmlNavigation() {
        client.get()
            .uri("/owners/details/3")
            .accept(MediaType.TEXT_HTML)
            .exchange()
            .expectStatus().isOk()
            .expectHeader().contentTypeCompatibleWith(MediaType.TEXT_HTML)
            .expectBody(String.class).value(body -> body.contains("<div id=\"app\"></div>"));
    }

    @Test
    void doesNotServeTheVueApplicationForApiRequests() {
        client.get()
            .uri("/api/customer/owners")
            .accept(MediaType.TEXT_HTML)
            .exchange()
            .expectStatus().isNotFound();
    }

    @Test
    void doesNotServeTheVueApplicationForWebjars() {
        client.get()
            .uri("/webjars/missing.js")
            .accept(MediaType.TEXT_HTML)
            .exchange()
            .expectStatus().isNotFound();
    }

    @Test
    void doesNotServeTheVueApplicationForScriptRequests() {
        client.get()
            .uri("/scripts/main.js")
            .accept(MediaType.ALL)
            .exchange()
            .expectStatus().isNotFound();
    }

    @Test
    void servesUnifiedDocumentationNavigation() {
        for (String path : List.of("/docs", "/docs/")) {
            client.get()
                .uri(path)
                .accept(MediaType.TEXT_HTML)
                .exchange()
                .expectStatus().isOk()
                .expectHeader().contentTypeCompatibleWith(MediaType.TEXT_HTML)
                .expectBody(String.class).value(body -> {
                    assertThat(body).contains("Единая документация API");
                    assertThat(body).contains("REST API");
                    assertThat(body).contains("gRPC API");
                    assertThat(body).doesNotContain("<div id=\"app\"></div>");
                });
        }
    }

    @Test
    void doesNotServeTheVueApplicationForApiDocumentation() {
        for (String path : List.of(
            "/v3/api-docs",
            "/v3/api-docs.yaml",
            "/v3/api-docs/swagger-config",
            "/swagger-ui.html",
            "/swagger-ui/index.html",
            "/scalar",
            "/scalar/")) {
            client.get()
                .uri(path)
                .accept(MediaType.TEXT_HTML)
                .exchange()
                .expectStatus().isNotFound();
        }
    }
}

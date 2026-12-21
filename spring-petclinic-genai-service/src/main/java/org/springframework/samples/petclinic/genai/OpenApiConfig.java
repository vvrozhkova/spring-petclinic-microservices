package org.springframework.samples.petclinic.genai;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI genaiServiceOpenApi() {
        return new OpenAPI()
            .info(new Info()
                .title("PetClinic GenAI Service API")
                .version("4.2.0")
                .description("""
                    GenAI service of Spring PetClinic: AI assistant that answers questions about veterinarians, owners, pets and visits, and can perform actions on the user's behalf.

                    Through the API Gateway the endpoint is exposed at `/api/genai/chatclient`.

                    `POST /chatclient` accepts the user message in the request body (the web UI sends a JSON string with `Content-Type: application/json`, for example `"Hello"`; a raw `text/plain` body is also accepted) and returns a plain-text LLM answer. The assistant is configured with Spring AI `ChatClient`, conversation memory (all requests share the `default` conversation id), and tools that can list owners, create owners, list vets, and add pets to owners by calling the customers and vets services.

                    If the LLM call fails, the service still responds with 200 OK and the fallback text `Chat is currently unavailable. Please try again later.`.
                    """));
    }
}

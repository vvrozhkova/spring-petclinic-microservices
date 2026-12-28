package org.springframework.samples.petclinic.genai;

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
    public OpenAPI genaiServiceOpenApi() {
        return new OpenAPI()
            .info(new Info()
                .title("PetClinic: API GenAI-сервиса")
                .version("4.2.0")
                .description("""
                    GenAI-сервис Spring PetClinic: ИИ-помощник, который отвечает на вопросы о ветеринарах, владельцах, питомцах и визитах и может выполнять действия от имени пользователя.

                    Через API Gateway эндпоинт доступен по пути `/api/genai/chatclient`.

                    ## Авторизация
                    Публичный трафик проходит через API Gateway, который требует bearer-токен для всех `/api/**`, кроме `POST /api/vet/auth/login`. Токен выдаёт `POST /api/vet/auth/login` (напрямую в `vets-service`: `POST /auth/login`); передавайте его в заголовке `Authorization: Bearer <token>` (в Swagger UI и Scalar нажмите **Authorize** и используйте схему `bearerAuth`). Без токена, с недействительным или просроченным токеном шлюз отвечает `401 Unauthorized` с телом `{"error":"unauthorized","message":"Authentication required."}`.

                    У самого GenAI-сервиса нет собственного auth-фильтра и проверки ролей: при прямом вызове на порту сервиса (в обход API Gateway) токен не проверяется. Рекомендуется обращаться к сервису только через API Gateway; в этом случае доступ разрешён любому аутентифицированному пользователю (`ADMIN` или `VET`). Публичные пути без токена на самом сервисе: `/actuator/**`, `/v3/api-docs/**`, `/swagger-ui/**`, `/scalar/**`, `/docs`, `/error`.

                    ## Эндпоинт
                    `POST /chatclient` принимает сообщение пользователя в теле запроса (веб-интерфейс отправляет JSON-строку с `Content-Type: application/json`, например `"Привет"`; необработанное тело `text/plain` также принимается) и возвращает ответ LLM в виде обычного текста. Помощник настроен с помощью Spring AI `ChatClient`, памяти диалога (все запросы используют общий идентификатор диалога `default`) и инструментов, которые могут получать списки владельцев и ветеринаров, создавать владельцев и добавлять питомцев владельцам, обращаясь к сервисам клиентов и ветеринаров.

                    Если вызов LLM завершается ошибкой, сервис всё равно отвечает 200 OK и запасным текстом `Chat is currently unavailable. Please try again later.`.
                    """))
            .addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME))
            .components(new Components()
                .addSecuritySchemes(BEARER_SCHEME, new SecurityScheme()
                    .type(SecurityScheme.Type.HTTP)
                    .scheme("bearer")
                    .bearerFormat("PetClinic token")
                    .description("Bearer-токен из ответа POST /api/vet/auth/login. Требование обеспечивается API Gateway; сам GenAI-сервис токен не проверяет.")));
    }
}

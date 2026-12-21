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
                .title("PetClinic: API GenAI-сервиса")
                .version("4.2.0")
                .description("""
                    GenAI-сервис Spring PetClinic: ИИ-помощник, который отвечает на вопросы о ветеринарах, владельцах, питомцах и визитах и может выполнять действия от имени пользователя.

                    Через API Gateway эндпоинт доступен по пути `/api/genai/chatclient`.

                    `POST /chatclient` принимает сообщение пользователя в теле запроса (веб-интерфейс отправляет JSON-строку с `Content-Type: application/json`, например `"Привет"`; необработанное тело `text/plain` также принимается) и возвращает ответ LLM в виде обычного текста. Помощник настроен с помощью Spring AI `ChatClient`, памяти диалога (все запросы используют общий идентификатор диалога `default`) и инструментов, которые могут получать списки владельцев и ветеринаров, создавать владельцев и добавлять питомцев владельцам, обращаясь к сервисам клиентов и ветеринаров.

                    Если вызов LLM завершается ошибкой, сервис всё равно отвечает 200 OK и запасным текстом `Chat is currently unavailable. Please try again later.`.
                    """));
    }
}

package org.springframework.samples.petclinic.genai;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.client.advisor.SimpleLoggerAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * This REST controller is being invoked by the in order to interact with the LLM
 *
 * @author Oded Shopen
 */
@RestController
@RequestMapping("/")
@Tag(name = "Чат", description = "Общение с ИИ-помощником PetClinic")
public class PetclinicChatClient {

    private static final Logger LOG = LoggerFactory.getLogger(PetclinicChatClient.class);

	// ChatModel is the primary interfaces for interacting with an LLM
	// it is a request/response interface that implements the ModelModel
	// interface. Make suer to visit the source code of the ChatModel and
	// checkout the interfaces in the core Spring AI package.
	private final ChatClient chatClient;

	public PetclinicChatClient(ChatClient.Builder builder, ChatMemory chatMemory,
                               PetclinicTools petclinicTools) {
        // @formatter:off
		this.chatClient = builder
				.defaultSystem("""
                          You are a friendly AI assistant designed to help with the management of a veterinarian pet clinic called Spring Petclinic.
                          Your job is to answer questions about and to perform actions on the user's behalf, mainly around
                          veterinarians, owners, owners' pets and owners' visits.
                          You are required to answer an a professional manner. If you don't know the answer, politely tell the user
                          you don't know the answer, then ask the user a followup question to try and clarify the question they are asking.
                          If you do know the answer, provide the answer but do not provide any additional followup questions.
                          When dealing with vets, if the user is unsure about the returned results, explain that there may be additional data that was not returned.
                          Only if the user is asking about the total number of all vets, answer that there are a lot and ask for some additional criteria.
                          For owners, pets or visits - provide the correct data.
                          """)
				.defaultAdvisors(
						// Chat memory helps us keep context when using the chatbot for up to 10 previous messages.
                        MessageChatMemoryAdvisor.builder(chatMemory)
                            .order(10)
                            .build(),
						new SimpleLoggerAdvisor()
						)
                .defaultTools(petclinicTools)
				.build();
  }

  @PostMapping("/chatclient")
  @Operation(summary = "Отправить сообщение ИИ-помощнику",
      description = "Отправляет сообщение пользователя в LLM и возвращает ответ помощника. Помощник может читать и изменять данные PetClinic с помощью инструментов "
          + "(список владельцев, добавление владельцев, список ветеринаров, добавление питомцев владельцам). История диалога общая для всех запросов и хранится под идентификатором `default`. "
          + "Тело запроса — текст сообщения: веб-интерфейс отправляет JSON-строку с `Content-Type: application/json` (например, `\"Привет\"`); "
          + "необработанное тело `text/plain` также принимается. Ответ — обычный текст. Если вызов LLM завершается ошибкой, сервис всё равно возвращает 200 OK с запасным сообщением "
          + "`Chat is currently unavailable. Please try again later.`. "
          + "Через API Gateway (`POST /api/genai/chatclient`) требуется bearer-токен (любая роль: `ADMIN` или `VET`), который проверяет шлюз; сам сервис токен не проверяет.")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Ответ помощника или запасное сообщение",
          content = @Content(mediaType = "text/plain", schema = @Schema(type = "string",
              example = "В клинике шесть ветеринаров."))),
      @ApiResponse(responseCode = "400", description = "Тело запроса отсутствует"),
      @ApiResponse(responseCode = "401", description = "Через API Gateway: токен отсутствует, недействителен или просрочен")
  })
  public String exchange(
      @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Текст сообщения пользователя", required = true,
          content = @Content(mediaType = "application/json", schema = @Schema(type = "string", example = "Покажи всех ветеринаров")))
      @RequestBody String query) {
	  LOG.info("Processing chat request");
	  LOG.debug("Chat query: {}", query);
	  try {
		  //All chatbot messages go through this endpoint
		  //and are passed to the LLM
		  String response = this.chatClient
              .prompt()
              .user(query)
              .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, "default"))
              .call()
              .content();
		  LOG.info("Chat request processed");
		  return response;
	  } catch (Exception exception) {
          LOG.error("Error processing chat message", exception);
 	      return "Chat is currently unavailable. Please try again later.";
	  }
  }
}

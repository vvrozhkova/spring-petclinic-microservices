package org.springframework.samples.petclinic.vets.config;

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
    public OpenAPI vetsServiceOpenApi() {
        return new OpenAPI()
            .info(new Info()
                .title("PetClinic: API сервиса ветеринаров")
                .version("4.2.0")
                .description("""
                    Сервис ветеринаров Spring PetClinic: вход ветеринаров и администраторов, справочник ветеринаров и их специализаций, а также регистрация новых ветеринаров администратором.

                    Через API Gateway эндпоинты доступны под `/api/vet` (например, `POST /api/vet/auth/login`, `GET /api/vet/vets`, `POST /api/vet/vets`, `GET /api/vet/auth/me`).

                    ## Авторизация и роли
                    Вход выполняется через публичный `POST /auth/login` (через шлюз — `POST /api/vet/auth/login`). Он принимает логин и пароль ветеринара или администратора и возвращает bearer-токен, логин, роль (`ADMIN` или `VET`), `vetId` (для ветеринара; у администратора `null`), имя и фамилию. Логин при проверке нечувствителен к регистру и пробелам по краям. Неверные учётные данные возвращают `401 Unauthorized`.

                    Передавайте токен в заголовке `Authorization: Bearer <token>` (в Swagger UI и Scalar нажмите **Authorize** и используйте схему `bearerAuth`). Токен подписан HMAC-SHA256 и действует `petclinic.auth.token-ttl-minutes` минут (по умолчанию 480); общий секрет задаётся `PETCLINIC_JWT_SECRET`.

                    Роли и доступ:
                    - `GET /auth/me` — любой аутентифицированный пользователь (`ADMIN` или `VET`), возвращает данные из токена;
                    - `GET /vets` и `GET /specialties` — любой аутентифицированный пользователь (`ADMIN` или `VET`), только чтение;
                    - `POST /vets` — **только `ADMIN`**. Для ветеринара возвращается `403 Forbidden` с `{"error":"forbidden","message":"You do not have permission to perform this action."}`.

                    Без токена или с недействительным/просроченным токеном защищённые эндпоинты возвращают `401 Unauthorized` в формате `{"error":"unauthorized","message":"Authentication required."}`. Публичные пути без токена: `POST /auth/login`, `/actuator/**`, `/v3/api-docs/**`, `/swagger-ui/**`, `/scalar/**`, `/docs`, `/error`.

                    ## Регистрация ветеринара
                    `POST /vets` доступен только администратору. Сервис создаёт ветеринара с переданными `firstName`, `lastName` и необязательным списком `specialtyIds` (неизвестные id игнорируются), автоматически генерирует уникальный логин из транслитерации имени и фамилии (до 60 символов; при совпадении добавляется числовой суффикс) и случайный пароль из 6 символов `[A-Za-z0-9]`. Логин и пароль возвращаются в ответе один раз (пароль в открытом виде в БД не хранится, сохраняется только PBKDF2-хеш). Кэш справочника ветеринаров очищается после регистрации.

                    Данные ветеринаров кэшируются; начальный справочник заполняется из схемы и данных базы данных.
                    """))
            .addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME))
            .components(new Components()
                .addSecuritySchemes(BEARER_SCHEME, new SecurityScheme()
                    .type(SecurityScheme.Type.HTTP)
                    .scheme("bearer")
                    .bearerFormat("PetClinic token")
                    .description("Bearer-токен из ответа POST /auth/login (через API Gateway: POST /api/vet/auth/login).")));
    }
}

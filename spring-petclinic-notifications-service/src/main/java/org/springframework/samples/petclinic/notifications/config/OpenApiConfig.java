package org.springframework.samples.petclinic.notifications.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI notificationsServiceOpenApi() {
        return new OpenAPI()
            .info(new Info()
                .title("PetClinic: API сервиса уведомлений")
                .version("4.2.0")
                .description("""
                    Сервис уведомлений Spring PetClinic: хранит ленту уведомлений и счётчик непрочитанных на базе Redis.

                    Через API Gateway эндпоинты доступны под `/api/notification` (например, `GET /api/notification/notifications`).

                    Сервис читает события Kafka `OwnerCreated`, `PetCreated`, `VisitCreated`, `AppointmentBooked` и `AppointmentCancelled` и преобразует их в уведомления типов `OWNER_CREATED`, `PET_CREATED`, `VISIT_CREATED`, `APPOINTMENT_BOOKED` и `APPOINTMENT_CANCELLED`. Напоминания о записях создают уведомления `APPOINTMENT_REMINDER` за `petclinic.notifications.reminder-lead-minutes` (по умолчанию 30) минут до записи.

                    Лента хранит не более `petclinic.notifications.max-items` (по умолчанию 200) последних элементов, дедуплицирует события в течение `petclinic.notifications.dedupe-ttl-hours` (по умолчанию 24) часов и ограничивает частоту событий каждого типа в минуту (`petclinic.notifications.rate-limit-per-minute`, по умолчанию 60).

                    Отметка неизвестного уведомления прочитанным ничего не делает и всё равно возвращает 204 No Content.
                    """));
    }
}

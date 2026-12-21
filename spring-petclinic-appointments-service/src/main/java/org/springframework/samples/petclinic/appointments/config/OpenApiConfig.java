package org.springframework.samples.petclinic.appointments.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI appointmentsServiceOpenApi() {
        return new OpenAPI()
            .info(new Info()
                .title("PetClinic: API сервиса записей")
                .version("4.2.0")
                .description("""
                    Сервис записей Spring PetClinic: бронирует и отменяет визиты к ветеринарам через схему временной брони слота.

                    Через API Gateway эндпоинты доступны под `/api/appointment` (например, `GET /api/appointment/appointments?vetId=1&date=2026-12-21`).

                    Бронирование состоит из двух шагов:
                    1. `POST /appointments/holds` резервирует слот `(vetId, date, time)` в Redis на ограниченное время (`petclinic.appointments.hold-ttl-seconds`, по умолчанию 300 секунд).
                    2. `POST /appointments` подтверждает бронь и создаёт запись. Если бронь отсутствует или истекла, сервис отвечает 410 Gone; если слот уже занят — 409 Conflict.

                    Расписания ветеринаров (`GET /appointments`) содержат только записи со статусом `BOOKED`, упорядоченные по времени, и кэшируются на `petclinic.appointments.schedule-cache-ttl-seconds` (по умолчанию 60 секунд).

                    Подтверждение и отмена записей отправляют события `AppointmentBooked` и `AppointmentCancelled` в топик Kafka `petclinic.appointments` через transactional outbox. Даты используются в формате `yyyy-MM-dd`, время — в формате `HH:mm`.
                    """));
    }
}

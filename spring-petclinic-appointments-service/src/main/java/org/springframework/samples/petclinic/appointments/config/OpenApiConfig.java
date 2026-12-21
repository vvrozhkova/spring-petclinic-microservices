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
                .title("PetClinic Appointments Service API")
                .version("4.2.0")
                .description("""
                    Appointments service of Spring PetClinic: books and cancels veterinary appointments using a slot-hold workflow.

                    Through the API Gateway the endpoints are exposed under `/api/appointment` (for example, `GET /api/appointment/appointments?vetId=1&date=2026-12-21`).

                    Booking is a two-step process:
                    1. `POST /appointments/holds` reserves a `(vetId, date, time)` slot in Redis for a limited time (`petclinic.appointments.hold-ttl-seconds`, default 300 seconds).
                    2. `POST /appointments` confirms the hold and creates the appointment. If the hold is missing or expired the service responds with 410 Gone; if the slot is already booked it responds with 409 Conflict.

                    Vet schedules (`GET /appointments`) contain only `BOOKED` appointments ordered by time and are cached for `petclinic.appointments.schedule-cache-ttl-seconds` (default 60 seconds).

                    Confirming and cancelling appointments emit `AppointmentBooked` and `AppointmentCancelled` events to Kafka topic `petclinic.appointments` through a transactional outbox. Dates use the `yyyy-MM-dd` format and times use `HH:mm`.
                    """));
    }
}

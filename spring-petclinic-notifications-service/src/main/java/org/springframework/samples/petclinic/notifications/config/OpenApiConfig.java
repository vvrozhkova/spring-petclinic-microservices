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
                .title("PetClinic Notifications Service API")
                .version("4.2.0")
                .description("""
                    Notifications service of Spring PetClinic: maintains a notification feed and unread counter backed by Redis.

                    Through the API Gateway the endpoints are exposed under `/api/notification` (for example, `GET /api/notification/notifications`).

                    The service consumes Kafka events `OwnerCreated`, `PetCreated`, `VisitCreated`, `AppointmentBooked` and `AppointmentCancelled` and turns them into notifications of type `OWNER_CREATED`, `PET_CREATED`, `VISIT_CREATED`, `APPOINTMENT_BOOKED` and `APPOINTMENT_CANCELLED`. Appointment reminders produce `APPOINTMENT_REMINDER` notifications `petclinic.notifications.reminder-lead-minutes` (default 30) before the appointment.

                    The feed keeps at most `petclinic.notifications.max-items` (default 200) most recent items, deduplicates events for `petclinic.notifications.dedupe-ttl-hours` (default 24) hours and rate-limits events per type per minute (`petclinic.notifications.rate-limit-per-minute`, default 60).

                    Marking an unknown notification as read is a no-op and still returns 204 No Content.
                    """));
    }
}

package org.springframework.samples.petclinic.api;

import de.codecentric.boot.admin.client.registration.ApplicationRegistrator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@ActiveProfiles("test")
@SpringBootTest
class ApiGatewayApplicationTests {

	@Autowired
	private ApplicationContext context;

	@Autowired
	private RouteLocator routeLocator;

	@Test
	void contextLoadsWithSbaClientDisabledByDefault() {
		assertThat(context.getBeanProvider(ApplicationRegistrator.class).getIfAvailable()).isNull();
	}

	@Test
	void routesRealtimeWebsocketWithoutRetryOrCircuitBreaker() {
		List<Route> routes = routeLocator.getRoutes().collectList().block();

		Route realtime = routes.stream()
			.filter((route) -> route.getId().equals("realtime-gateway-service"))
			.findFirst()
			.orElseThrow();
		assertThat(realtime.getUri().toString()).isEqualTo("lb:ws://realtime-gateway-service");
		assertThat(realtime.getFilters()).hasSize(1);

		Route vets = routes.stream()
			.filter((route) -> route.getId().equals("vets-service"))
			.findFirst()
			.orElseThrow();
		assertThat(vets.getFilters()).hasSize(3);
	}

}

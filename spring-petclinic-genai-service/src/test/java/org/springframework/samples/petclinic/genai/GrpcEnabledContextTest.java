package org.springframework.samples.petclinic.genai;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.ApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = {
    "management.server.port=0",
    "spring.cloud.config.enabled=false",
    "eureka.client.enabled=false",
    "petclinic.grpc.enabled=true"
})
class GrpcEnabledContextTest {

    @Autowired
    private ApplicationContext context;

    @Test
    void usesGrpcClientsInsteadOfRest() {
        assertThat(context.getBean(CustomersClient.class)).isInstanceOf(GrpcCustomersClient.class);
        assertThat(context.getBean(VetsClient.class)).isInstanceOf(GrpcVetsClient.class);
        assertThat(context.getBeansOfType(RestCustomersClient.class)).isEmpty();
        assertThat(context.getBeansOfType(RestVetsClient.class)).isEmpty();
    }
}

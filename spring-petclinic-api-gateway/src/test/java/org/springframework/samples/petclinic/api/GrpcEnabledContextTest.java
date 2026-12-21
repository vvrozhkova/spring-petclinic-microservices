package org.springframework.samples.petclinic.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.samples.petclinic.api.application.CustomersGrpcServiceClient;
import org.springframework.samples.petclinic.api.application.CustomersRestServiceClient;
import org.springframework.samples.petclinic.api.application.CustomersServiceClient;
import org.springframework.samples.petclinic.api.application.VisitsGrpcServiceClient;
import org.springframework.samples.petclinic.api.application.VisitsRestServiceClient;
import org.springframework.samples.petclinic.api.application.VisitsServiceClient;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@ActiveProfiles("test")
@SpringBootTest(properties = "petclinic.grpc.enabled=true")
class GrpcEnabledContextTest {

    @Autowired
    private ApplicationContext context;

    @Test
    void usesGrpcClientsInsteadOfRest() {
        assertThat(context.getBean(CustomersServiceClient.class)).isInstanceOf(CustomersGrpcServiceClient.class);
        assertThat(context.getBean(VisitsServiceClient.class)).isInstanceOf(VisitsGrpcServiceClient.class);
        assertThat(context.getBeansOfType(CustomersRestServiceClient.class)).isEmpty();
        assertThat(context.getBeansOfType(VisitsRestServiceClient.class)).isEmpty();
    }
}

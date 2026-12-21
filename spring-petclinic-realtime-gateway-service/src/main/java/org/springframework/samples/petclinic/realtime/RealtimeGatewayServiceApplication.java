package org.springframework.samples.petclinic.realtime;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@EnableDiscoveryClient
@ConfigurationPropertiesScan
@SpringBootApplication
public class RealtimeGatewayServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(RealtimeGatewayServiceApplication.class, args);
    }
}

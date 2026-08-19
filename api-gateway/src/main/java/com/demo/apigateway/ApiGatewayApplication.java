package com.demo.apigateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Spring Cloud Gateway - the single door into the system.
 *
 * This is the only service exposed outside the cluster (via a NodePort Service),
 * so Postman only ever needs to know one address: http://localhost:30080
 */
@SpringBootApplication
public class ApiGatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }
}

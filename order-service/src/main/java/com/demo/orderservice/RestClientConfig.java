package com.demo.orderservice;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

/**
 * Two HTTP clients pointed at the other services.
 *
 * The base URLs come from application.yml and default to plain Kubernetes
 * Service names: http://user-service:8081 and http://payment-service:8083.
 *
 * That is the whole point of a Kubernetes Service - "user-service" is a real,
 * resolvable DNS name inside the cluster, and it stays valid even when Pods
 * are destroyed and recreated with brand new IP addresses.
 */
@Configuration
public class RestClientConfig {

    @Bean
    RestClient userClient(@Value("${services.user.url}") String baseUrl) {
        return RestClient.builder().baseUrl(baseUrl).build();
    }

    @Bean
    RestClient paymentClient(@Value("${services.payment.url}") String baseUrl) {
        return RestClient.builder().baseUrl(baseUrl).build();
    }
}

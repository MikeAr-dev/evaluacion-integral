package com.isil.edu.pe.pedidos.reportes.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class PedidosClientConfig {

    @Bean
    @LoadBalanced
    public RestClient.Builder loadBalancedRestClientBuilder() {
        return RestClient.builder();
    }

    @Bean
    public RestClient pedidosRestClient(
            RestClient.Builder loadBalancedRestClientBuilder,
            @Value("${pedidos.service.base-url:http://pedidos-service}") String baseUrl) {
        return loadBalancedRestClientBuilder
                .baseUrl(baseUrl)
                .build();
    }
}
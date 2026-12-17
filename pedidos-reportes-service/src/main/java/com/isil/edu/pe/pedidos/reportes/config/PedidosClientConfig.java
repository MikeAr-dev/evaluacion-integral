package com.isil.edu.pe.pedidos.reportes.config;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class PedidosClientConfig {

    /**
     * Builder por defecto (sin balanceo). Es @Primary para que la infraestructura
     * (por ejemplo, el cliente de Eureka) no reciba el builder balanceado: si lo
     * recibiera, intentaría resolver "localhost:8761" como un servicio y no podría registrarse.
     */
    @Bean
    @Primary
    public RestClient.Builder restClientBuilder() {
        return RestClient.builder();
    }

    /** Builder balanceado: resuelve nombres lógicos de Eureka (http://pedidos-service). */
    @Bean
    @LoadBalanced
    public RestClient.Builder loadBalancedRestClientBuilder() {
        return RestClient.builder();
    }

    /**
     * RestClient balanceado (lb vía Eureka) con timeouts configurables.
     * No hay reintentos: la consulta es de solo lectura y un timeout se informa como 503.
     */
    @Bean
    public RestClient pedidosRestClient(
            @LoadBalanced RestClient.Builder loadBalancedRestClientBuilder,
            @Value("${pedidos.service.base-url:http://pedidos-service}") String baseUrl,
            @Value("${pedidos.service.connect-timeout-ms:2000}") long connectTimeoutMs,
            @Value("${pedidos.service.read-timeout-ms:3000}") long readTimeoutMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(connectTimeoutMs));
        factory.setReadTimeout(Duration.ofMillis(readTimeoutMs));
        return loadBalancedRestClientBuilder
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .build();
    }
}

package com.isil.edu.pe.pedidos.reportes.client;

import com.isil.edu.pe.pedidos.reportes.controller.dto.PedidoRevisionReporteDto;
import com.isil.edu.pe.pedidos.reportes.exception.PedidosServiceNoDisponibleException;
import java.util.List;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class PedidosServiceClient {

    private final RestClient pedidosRestClient;

    public PedidosServiceClient(RestClient pedidosRestClient) {
        this.pedidosRestClient = pedidosRestClient;
    }

    public List<PedidoRevisionReporteDto> obtenerRevisiones(String estado) {
        try {
            List<PedidoRevisionReporteDto> respuesta = pedidosRestClient.get()
                    .uri(uriBuilder -> {
                        var builder = uriBuilder.path("/api/v1/pedidos/revisiones");
                        if (estado != null && !estado.isBlank()) {
                            builder.queryParam("estado", estado);
                        }
                        return builder.build();
                    })
                    .retrieve()
                    .body(new ParameterizedTypeReference<List<PedidoRevisionReporteDto>>() {});

            return respuesta != null ? respuesta : List.of();
        } catch (RestClientException ex) {
            throw new PedidosServiceNoDisponibleException(
                    "No fue posible consultar las revisiones desde pedidos-service.",
                    ex
            );
        }
    }
}
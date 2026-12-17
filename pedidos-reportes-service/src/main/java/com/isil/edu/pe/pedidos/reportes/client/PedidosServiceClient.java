package com.isil.edu.pe.pedidos.reportes.client;

import com.isil.edu.pe.pedidos.reportes.controller.dto.PedidoRevisionReporteDto;
import com.isil.edu.pe.pedidos.reportes.exception.PedidosServiceNoDisponibleException;
import com.isil.edu.pe.pedidos.reportes.exception.SolicitudInvalidaException;
import java.util.List;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Cliente HTTP hacia pedidos-service (propietario de las revisiones).
 * Reportes no lee las tablas de revisión de MySQL: consume este contrato.
 */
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
        } catch (RestClientResponseException ex) {
            // Un 400 de Pedidos es un error del cliente, no una caída de la dependencia.
            if (ex.getStatusCode().value() == HttpStatus.BAD_REQUEST.value()) {
                throw new SolicitudInvalidaException(detalle(ex), ex);
            }
            throw noDisponible(ex);
        } catch (RestClientException ex) {
            // Conexión rechazada, timeout, instancia no registrada en Eureka, etc.
            throw noDisponible(ex);
        }
    }

    private static String detalle(RestClientResponseException ex) {
        try {
            ProblemDetail problem = ex.getResponseBodyAs(ProblemDetail.class);
            if (problem != null && problem.getDetail() != null) {
                return problem.getDetail();
            }
        } catch (RuntimeException ignored) {
            // Cuerpo no legible: se usa el mensaje genérico.
        }
        return "Solicitud inválida para la consulta de revisiones.";
    }

    private static PedidosServiceNoDisponibleException noDisponible(Exception ex) {
        return new PedidosServiceNoDisponibleException(
                "No fue posible consultar las revisiones desde pedidos-service.", ex);
    }
}

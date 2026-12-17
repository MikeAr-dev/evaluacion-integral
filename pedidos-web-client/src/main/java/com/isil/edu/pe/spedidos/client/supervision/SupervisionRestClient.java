package com.isil.edu.pe.spedidos.client.supervision;

import com.isil.edu.pe.spedidos.client.supervision.dto.CrearRevisionRequest;
import com.isil.edu.pe.spedidos.client.supervision.dto.EstadisticasRevisionResponse;
import com.isil.edu.pe.spedidos.client.supervision.dto.PedidoRevisionResponse;
import com.isil.edu.pe.spedidos.client.supervision.dto.RevisionRegistradaResponse;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Cliente de supervisión. Usa el RestClient con base en el Gateway (18080):
 * <ul>
 *   <li>GET  /api/v1/reportes/revisiones?estado=...</li>
 *   <li>GET  /api/v1/reportes/estadisticas/revisiones</li>
 *   <li>POST /api/v1/pedidos/{id}/revisiones</li>
 * </ul>
 * No reintenta el POST tras un timeout: el resultado podría haberse confirmado.
 */
@Component
public class SupervisionRestClient implements SupervisionClient {

  private static final Logger log = LoggerFactory.getLogger(SupervisionRestClient.class);

  private final RestClient http;

  public SupervisionRestClient(@Qualifier("pedidosGatewayClient") RestClient http) {
    this.http = http;
  }

  @Override
  public List<PedidoRevisionResponse> listarRevisiones(String estado) {
    try {
      List<PedidoRevisionResponse> lista = http.get()
          .uri(b -> {
            b.path("/api/v1/reportes/revisiones");
            if (estado != null && !estado.isBlank()) {
              b.queryParam("estado", estado);
            }
            return b.build();
          })
          .accept(MediaType.APPLICATION_JSON)
          .retrieve()
          .body(new ParameterizedTypeReference<List<PedidoRevisionResponse>>() { });
      return lista == null ? List.of() : lista;
    } catch (RestClientResponseException e) {
      if (e.getStatusCode().value() == 400) {
        throw new RevisionRechazadaException(400, "El filtro de estado no es válido.", e);
      }
      throw noDisponible("listar revisiones", e);
    } catch (RestClientException e) {
      throw noDisponible("listar revisiones", e);
    }
  }

  @Override
  public EstadisticasRevisionResponse obtenerEstadisticas() {
    try {
      EstadisticasRevisionResponse r = http.get()
          .uri("/api/v1/reportes/estadisticas/revisiones")
          .accept(MediaType.APPLICATION_JSON)
          .retrieve()
          .body(EstadisticasRevisionResponse.class);
      if (r == null) {
        throw new SupervisionNoDisponibleException("El resumen de revisiones llegó vacío.", null);
      }
      return r;
    } catch (RestClientException e) {
      throw noDisponible("obtener el resumen", e);
    }
  }

  @Override
  public RevisionRegistradaResponse revisar(long pedidoId, String observacion) {
    try {
      RevisionRegistradaResponse r = http.post()
          .uri("/api/v1/pedidos/{id}/revisiones", pedidoId)
          .contentType(MediaType.APPLICATION_JSON)
          .body(new CrearRevisionRequest(observacion))
          .retrieve()
          .body(RevisionRegistradaResponse.class);
      if (r == null) {
        throw new SupervisionNoDisponibleException(
            "Resultado no confirmado. Revise el listado antes de repetir la revisión.", null);
      }
      return r;
    } catch (RestClientResponseException e) {
      int status = e.getStatusCode().value();
      switch (status) {
        case 400 -> throw new RevisionRechazadaException(400, detalle(e, "Datos de revisión inválidos."), e);
        case 404 -> throw new RevisionRechazadaException(404, "El pedido #" + pedidoId + " no existe.", e);
        case 409 -> throw new RevisionRechazadaException(409, "El pedido #" + pedidoId + " ya fue revisado.", e);
        default -> {
          log.warn("Revisión de pedido {} respondió HTTP {}", pedidoId, status);
          throw new SupervisionNoDisponibleException(
              "Resultado no confirmado. Revise el listado antes de repetir la revisión.", e);
        }
      }
    } catch (RestClientException e) {
      log.warn("Revisión de pedido {} sin respuesta: {}", pedidoId, e.getMessage());
      throw new SupervisionNoDisponibleException(
          "Resultado no confirmado. Revise el listado antes de repetir la revisión.", e);
    }
  }

  private static String detalle(RestClientResponseException e, String porDefecto) {
    try {
      ProblemDetail p = e.getResponseBodyAs(ProblemDetail.class);
      if (p != null && p.getDetail() != null && !p.getDetail().isBlank()) {
        return p.getDetail();
      }
    } catch (RuntimeException ignored) {
      // Cuerpo no legible: mensaje por defecto.
    }
    return porDefecto;
  }

  private static SupervisionNoDisponibleException noDisponible(String accion, Exception e) {
    log.warn("No fue posible {} mediante Gateway: {}", accion, e.getMessage());
    return new SupervisionNoDisponibleException(
        "El servicio de supervisión no está disponible en este momento. Intente nuevamente.", e);
  }
}

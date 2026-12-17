package com.isil.edu.pe.spedidos.client.supervision;

import com.isil.edu.pe.spedidos.client.supervision.dto.EstadisticasRevisionResponse;
import com.isil.edu.pe.spedidos.client.supervision.dto.PedidoRevisionResponse;
import com.isil.edu.pe.spedidos.client.supervision.dto.RevisionRegistradaResponse;
import java.util.List;

/** Operaciones de supervisión; todas pasan por el API Gateway. */
public interface SupervisionClient {

  List<PedidoRevisionResponse> listarRevisiones(String estado);

  EstadisticasRevisionResponse obtenerEstadisticas();

  RevisionRegistradaResponse revisar(long pedidoId, String observacion);
}

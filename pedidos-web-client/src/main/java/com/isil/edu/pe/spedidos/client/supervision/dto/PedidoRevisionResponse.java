package com.isil.edu.pe.spedidos.client.supervision.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

/** Fila de GET /api/v1/reportes/revisiones (observacion y fechaRevision nulos si está pendiente). */
@Getter
@Setter
public class PedidoRevisionResponse {
  private Long pedidoId;
  private String cliente;
  private String productoCodigo;
  private BigDecimal total;
  private boolean revisado;
  private String observacion;
  private LocalDateTime fechaRevision;
}

package com.isil.edu.pe.spedidos.client.supervision.dto;

import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

/** Respuesta 201 de POST /api/v1/pedidos/{id}/revisiones. */
@Getter
@Setter
public class RevisionRegistradaResponse {
  private Long pedidoId;
  private boolean revisado;
  private String observacion;
  private LocalDateTime fechaRevision;
}

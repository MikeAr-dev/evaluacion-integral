package com.isil.edu.pe.spedidos.client.supervision.dto;

/** Cuerpo de POST /api/v1/pedidos/{id}/revisiones: {"observacion":"Conforme"}. */
public record CrearRevisionRequest(String observacion) {
}

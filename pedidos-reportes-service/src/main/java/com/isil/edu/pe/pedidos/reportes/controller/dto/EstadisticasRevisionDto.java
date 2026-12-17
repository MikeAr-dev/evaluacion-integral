package com.isil.edu.pe.pedidos.reportes.controller.dto;

import java.math.BigDecimal;

/**
 * Contrato de GET /api/v1/reportes/estadisticas/revisiones.
 * porcentajeRevisado es 0 cuando no hay pedidos.
 */
public record EstadisticasRevisionDto(
        long totalPedidos,
        long totalRevisados,
        long totalPendientes,
        BigDecimal porcentajeRevisado
) {}

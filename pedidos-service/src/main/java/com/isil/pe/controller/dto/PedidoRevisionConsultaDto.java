package com.isil.pe.controller.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PedidoRevisionConsultaDto(
        Long pedidoId,
        String cliente,
        String productoCodigo,
        BigDecimal total,
        boolean revisado,
        String observacion,
        LocalDateTime fechaRevision
) {}
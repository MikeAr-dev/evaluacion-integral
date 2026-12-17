package com.isil.pe.controller.dto;

import java.time.LocalDateTime;

public record RevisionPedidoResponse(
        Long pedidoId,
        boolean revisado,
        String observacion,
        LocalDateTime fechaRevision
) {}
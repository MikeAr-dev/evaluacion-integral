package com.isil.pe.service;

import com.isil.pe.controller.dto.PedidoRevisionConsultaDto;
import com.isil.pe.controller.dto.RevisionPedidoResponse;
import com.isil.pe.exception.PedidoNoEncontradoException;
import com.isil.pe.exception.RevisionDuplicadaException;
import com.isil.pe.exception.SolicitudInvalidaException;
import com.isil.pe.repository.PedidoOperacionJdbcRepository;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PedidoRevisionService {

    /** Coincide con VARCHAR(500) de pedido_revision.observacion. */
    static final int OBSERVACION_MAX = 500;

    private final PedidoOperacionJdbcRepository pedidoOperacionJdbcRepository;

    public PedidoRevisionService(PedidoOperacionJdbcRepository pedidoOperacionJdbcRepository) {
        this.pedidoOperacionJdbcRepository = pedidoOperacionJdbcRepository;
    }

    @Transactional
    public RevisionPedidoResponse registrarRevision(long pedidoId, String observacion) {
        if (pedidoId <= 0) {
            throw new SolicitudInvalidaException("El ID del pedido debe ser mayor que cero.");
        }
        if (observacion == null || observacion.isBlank()) {
            throw new SolicitudInvalidaException("La observación no puede estar vacía.");
        }
        if (observacion.trim().length() > OBSERVACION_MAX) {
            throw new SolicitudInvalidaException(
                    "La observación no puede superar " + OBSERVACION_MAX + " caracteres.");
        }

        Boolean revisadoActual = pedidoOperacionJdbcRepository.obtenerEstadoRevisadoPedido(pedidoId)
                .orElseThrow(() -> new PedidoNoEncontradoException("No existe el pedido con ID: " + pedidoId));

        if (Boolean.TRUE.equals(revisadoActual) || pedidoOperacionJdbcRepository.existeRevisionPorPedidoId(pedidoId)) {
            throw new RevisionDuplicadaException("El pedido con ID " + pedidoId + " ya fue revisado.");
        }

        int filasActualizadas = pedidoOperacionJdbcRepository.marcarPedidoComoRevisadoCondicional(pedidoId);
        if (filasActualizadas != 1) {
            throw new RevisionDuplicadaException("El pedido con ID " + pedidoId + " ya fue revisado o no pudo actualizarse.");
        }

        // DATETIME(6) guarda microsegundos: se trunca para que el 201 y el listado muestren la misma fecha.
        LocalDateTime fechaRevision = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);
        String observacionLimpia = observacion.trim();

        try {
            int filasInsertadas = pedidoOperacionJdbcRepository.insertarPedidoRevision(
                    pedidoId,
                    observacionLimpia,
                    fechaRevision
            );
            if (filasInsertadas != 1) {
                throw new IllegalStateException("No se pudo insertar el registro de revisión para el pedido " + pedidoId);
            }
        } catch (DataIntegrityViolationException ex) {
            throw new RevisionDuplicadaException("Ya existe una revisión registrada para el pedido con ID: " + pedidoId);
        }

        return new RevisionPedidoResponse(pedidoId, true, observacionLimpia, fechaRevision);
    }

    @Transactional(readOnly = true)
    public List<PedidoRevisionConsultaDto> consultarRevisiones(String estado) {
        if (estado == null || estado.isBlank()) {
            return pedidoOperacionJdbcRepository.listarRevisiones(null);
        }

        String normalizado = estado.trim().toUpperCase(Locale.ROOT);
        return switch (normalizado) {
            case "PENDIENTE" -> pedidoOperacionJdbcRepository.listarRevisiones(false);
            case "REVISADO" -> pedidoOperacionJdbcRepository.listarRevisiones(true);
            default -> throw new SolicitudInvalidaException(
                    "Estado inválido: '" + estado + "'. Valores permitidos: PENDIENTE, REVISADO."
            );
        };
    }
}
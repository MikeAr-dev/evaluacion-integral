package com.isil.edu.pe.pedidos.reportes.service;

import com.isil.edu.pe.pedidos.reportes.client.PedidosServiceClient;
import com.isil.edu.pe.pedidos.reportes.controller.dto.EstadisticasRevisionDto;
import com.isil.edu.pe.pedidos.reportes.controller.dto.PedidoRevisionReporteDto;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class RevisionReporteService {

    private final PedidosServiceClient pedidosServiceClient;

    public RevisionReporteService(PedidosServiceClient pedidosServiceClient) {
        this.pedidosServiceClient = pedidosServiceClient;
    }

    public List<PedidoRevisionReporteDto> listarRevisiones(String estado) {
        return pedidosServiceClient.obtenerRevisiones(estado);
    }

    public EstadisticasRevisionDto obtenerEstadisticasRevisiones() {
        List<PedidoRevisionReporteDto> todos = pedidosServiceClient.obtenerRevisiones(null);

        long total = todos.size();
        long revisados = todos.stream().filter(PedidoRevisionReporteDto::revisado).count();
        long pendientes = total - revisados;

        BigDecimal porcentajeRevisados = total == 0
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.valueOf(revisados * 100.0)
                  .divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);

        BigDecimal importeRevisados = todos.stream()
                .filter(PedidoRevisionReporteDto::revisado)
                .map(p -> p.total() != null ? p.total() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal importePendientes = todos.stream()
                .filter(p -> !p.revisado())
                .map(p -> p.total() != null ? p.total() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new EstadisticasRevisionDto(
                total,
                revisados,
                pendientes,
                porcentajeRevisados,
                importeRevisados,
                importePendientes
        );
    }
}
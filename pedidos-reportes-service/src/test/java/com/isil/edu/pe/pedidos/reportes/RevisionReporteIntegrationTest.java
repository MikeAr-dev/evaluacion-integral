package com.isil.edu.pe.pedidos.reportes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.isil.edu.pe.pedidos.reportes.client.PedidosServiceClient;
import com.isil.edu.pe.pedidos.reportes.controller.dto.EstadisticasRevisionDto;
import com.isil.edu.pe.pedidos.reportes.controller.dto.PedidoRevisionReporteDto;
import com.isil.edu.pe.pedidos.reportes.exception.PedidosServiceNoDisponibleException;
import com.isil.edu.pe.pedidos.reportes.repository.PedidoReporteJdbcRepository;
import com.isil.edu.pe.pedidos.reportes.service.RevisionReporteService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class RevisionReporteIntegrationTest {

    @Autowired
    private RevisionReporteService revisionReporteService;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PedidosServiceClient pedidosServiceClient;

    // Evita depender de una conexión JDBC activa en el arranque del contexto de prueba
    @MockitoBean
    private PedidoReporteJdbcRepository pedidoReporteJdbcRepository;

    @Test
    void debeListarRevisionesFiltradasPorEstado() {
        PedidoRevisionReporteDto pendiente = new PedidoRevisionReporteDto(
                10L,
                "Ana",
                "PROD004",
                new BigDecimal("120.00"),
                false,
                null,
                null
        );
        when(pedidosServiceClient.obtenerRevisiones("PENDIENTE")).thenReturn(List.of(pendiente));

        List<PedidoRevisionReporteDto> resultado = revisionReporteService.listarRevisiones("PENDIENTE");

        assertThat(resultado).hasSize(1);
        assertThat(resultado.get(0).pedidoId()).isEqualTo(10L);
        assertThat(resultado.get(0).revisado()).isFalse();
    }

    @Test
    void debeCalcularEstadisticasDeRevisionesCorrectamente() {
        List<PedidoRevisionReporteDto> datos = List.of(
                new PedidoRevisionReporteDto(
                        1L, "Juan", "PROD001", new BigDecimal("100.00"),
                        true, "Ok", LocalDateTime.now()
                ),
                new PedidoRevisionReporteDto(
                        2L, "Carlos", "PROD002", new BigDecimal("50.00"),
                        false, null, null
                )
        );
        when(pedidosServiceClient.obtenerRevisiones(null)).thenReturn(datos);

        EstadisticasRevisionDto stats = revisionReporteService.obtenerEstadisticasRevisiones();

        assertThat(stats.totalPedidos()).isEqualTo(2);
        assertThat(stats.pedidosRevisados()).isEqualTo(1);
        assertThat(stats.pedidosPendientes()).isEqualTo(1);
        assertThat(stats.porcentajeRevisados()).isEqualByComparingTo("50.00");
        assertThat(stats.importeTotalRevisados()).isEqualByComparingTo("100.00");
        assertThat(stats.importeTotalPendientes()).isEqualByComparingTo("50.00");
    }

    @Test
    void debeRetornar503CuandoPedidosServiceNoEstaDisponible() throws Exception {
        when(pedidosServiceClient.obtenerRevisiones(any()))
                .thenThrow(new PedidosServiceNoDisponibleException("Servicio caído", new RuntimeException("Connection refused")));

        mockMvc.perform(get("/api/v1/pedidos/revisiones"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503));
    }
}
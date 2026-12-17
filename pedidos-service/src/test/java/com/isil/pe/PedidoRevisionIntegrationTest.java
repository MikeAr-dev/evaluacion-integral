package com.isil.pe;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.isil.pe.controller.dto.RevisionPedidoResponse;
import com.isil.pe.repository.PedidoOperacionJdbcRepository;
import com.isil.pe.service.PedidoRevisionService;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PedidoRevisionIntegrationTest {

    @Autowired
    private PedidoRevisionService pedidoRevisionService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private MockMvc mockMvc;

    @MockitoSpyBean
    private PedidoOperacionJdbcRepository pedidoOperacionJdbcRepository;

    @Test
    void debeRegistrarRevisionValidaConCommit() {
        Long pedidoId = insertarPedidoPendienteDePrueba();

        RevisionPedidoResponse respuesta = pedidoRevisionService.registrarRevision(pedidoId, "Conforme");

        assertThat(respuesta.pedidoId()).isEqualTo(pedidoId);
        assertThat(respuesta.revisado()).isTrue();
        assertThat(respuesta.observacion()).isEqualTo("Conforme");

        Boolean revisadoEnBd = jdbcTemplate.queryForObject(
                "SELECT revisado FROM pedido WHERE id = ?",
                Boolean.class,
                pedidoId
        );
        Integer totalRevisiones = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pedido_revision WHERE pedido_id = ?",
                Integer.class,
                pedidoId
        );

        assertThat(revisadoEnBd).isTrue();
        assertThat(totalRevisiones).isEqualTo(1);
    }

    @Test
    void debeHacerRollbackSiFallaInsertDespuesDeUpdate() {
        Long pedidoId = insertarPedidoPendienteDePrueba();

        doThrow(new RuntimeException("Fallo simulado en INSERT"))
                .when(pedidoOperacionJdbcRepository)
                .insertarPedidoRevision(
                        eq(pedidoId),
                        anyString(),
                        any(LocalDateTime.class)
                );

        assertThatThrownBy(() -> pedidoRevisionService.registrarRevision(pedidoId, "Observacion con fallo"))
                .isInstanceOf(RuntimeException.class);

        Boolean revisadoEnBd = jdbcTemplate.queryForObject(
                "SELECT revisado FROM pedido WHERE id = ?",
                Boolean.class,
                pedidoId
        );
        Integer totalRevisiones = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pedido_revision WHERE pedido_id = ?",
                Integer.class,
                pedidoId
        );

        assertThat(revisadoEnBd).isFalse();
        assertThat(totalRevisiones).isZero();
    }

    @Test
    void debeRetornar400CuandoObservacionEstaVaciaViaMockMvc() throws Exception {
        Long pedidoId = insertarPedidoPendienteDePrueba();

        mockMvc.perform(
                        post("/api/v1/pedidos/{id}/revisiones", pedidoId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"observacion\":\"   \"}")
                )
                .andExpect(status().isBadRequest());
    }

    @Test
    void debeRetornar201YLuego409CuandoSeRepiteLaRevisionViaMockMvc() throws Exception {
        Long pedidoId = insertarPedidoPendienteDePrueba();

        mockMvc.perform(post("/api/v1/pedidos/{id}/revisiones", pedidoId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"observacion\":\"Conforme\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pedidoId").value(pedidoId))
                .andExpect(jsonPath("$.revisado").value(true))
                .andExpect(jsonPath("$.observacion").value("Conforme"))
                .andExpect(jsonPath("$.fechaRevision").exists());

        mockMvc.perform(post("/api/v1/pedidos/{id}/revisiones", pedidoId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"observacion\":\"Otra observacion\"}"))
                .andExpect(status().isConflict());

        String observacion = jdbcTemplate.queryForObject(
                "SELECT observacion FROM pedido_revision WHERE pedido_id = ?", String.class, pedidoId);
        Integer filas = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pedido_revision WHERE pedido_id = ?", Integer.class, pedidoId);
        assertThat(observacion).isEqualTo("Conforme");
        assertThat(filas).isEqualTo(1);
    }

    @Test
    void debeRetornar404CuandoElPedidoNoExisteY400ConEstadoInvalido() throws Exception {
        mockMvc.perform(post("/api/v1/pedidos/{id}/revisiones", 999_999)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"observacion\":\"Conforme\"}"))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/pedidos/revisiones").param("estado", "OTRO"))
                .andExpect(status().isBadRequest());
    }

    private Long insertarPedidoPendienteDePrueba() {
        jdbcTemplate.update(
                """
                INSERT INTO pedido (cantidad, cliente, fecha, precio_unitario, producto_codigo, producto_nombre, total, revisado)
                VALUES (1, 'Cliente Test', NOW(), 50.00, 'PROD001', 'Producto Test', 50.00, false)
                """
        );
        return jdbcTemplate.queryForObject("SELECT MAX(id) FROM pedido", Long.class);
    }
}
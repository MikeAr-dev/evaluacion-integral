package com.isil.edu.pe.spedidos.controller;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import com.isil.edu.pe.spedidos.client.supervision.RevisionRechazadaException;
import com.isil.edu.pe.spedidos.client.supervision.SupervisionClient;
import com.isil.edu.pe.spedidos.client.supervision.SupervisionNoDisponibleException;
import com.isil.edu.pe.spedidos.client.supervision.dto.EstadisticasRevisionResponse;
import com.isil.edu.pe.spedidos.client.supervision.dto.RevisionRegistradaResponse;
import com.isil.edu.pe.spedidos.config.SecurityConfig;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(SupervisionController.class)
@Import(SecurityConfig.class)
class SupervisionControllerTest {

  @Autowired
  private MockMvc mockMvc;

  @MockitoBean
  private SupervisionClient supervisionClient;

  @Test
  void consultaPuedeVerLaSupervisionPeroNoRevisar() throws Exception {
    when(supervisionClient.listarRevisiones("PENDIENTE")).thenReturn(List.of());
    when(supervisionClient.obtenerEstadisticas()).thenReturn(new EstadisticasRevisionResponse());

    mockMvc.perform(get("/supervision/pedidos").param("estado", "pendiente")
            .with(user("consulta").roles("CONSULTA")))
        .andExpect(status().isOk())
        .andExpect(view().name("supervision-pedidos"))
        .andExpect(model().attribute("estado", "PENDIENTE"))
        .andExpect(model().attribute("puedeRevisar", false));

    mockMvc.perform(post("/supervision/pedidos/1/revisar").param("observacion", "Conforme")
            .with(user("consulta").roles("CONSULTA")).with(csrf()))
        .andExpect(status().isForbidden());
    verify(supervisionClient, never()).revisar(anyLong(), anyString());
  }

  @Test
  void revisarSinCsrfEsRechazado() throws Exception {
    mockMvc.perform(post("/supervision/pedidos/1/revisar").param("observacion", "Conforme")
            .with(user("operador").roles("OPERADOR")))
        .andExpect(status().isForbidden());
    verify(supervisionClient, never()).revisar(anyLong(), anyString());
  }

  @Test
  void revisionExitosaRedirigePrg() throws Exception {
    when(supervisionClient.revisar(5L, "Conforme")).thenReturn(new RevisionRegistradaResponse());

    mockMvc.perform(post("/supervision/pedidos/5/revisar").param("observacion", "Conforme")
            .with(user("operador").roles("OPERADOR")).with(csrf()))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/supervision/pedidos"))
        .andExpect(flash().attribute("exito", "Pedido #5 revisado correctamente."));
  }

  @Test
  void revisionDuplicadaMuestraMensajeComprensible() throws Exception {
    when(supervisionClient.revisar(5L, "Conforme"))
        .thenThrow(new RevisionRechazadaException(409, "El pedido #5 ya fue revisado.", null));

    mockMvc.perform(post("/supervision/pedidos/5/revisar").param("observacion", "Conforme")
            .param("estado", "PENDIENTE")
            .with(user("operador").roles("OPERADOR")).with(csrf()))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/supervision/pedidos?estado=PENDIENTE"))
        .andExpect(flash().attribute("error", "El pedido #5 ya fue revisado."));
  }

  @Test
  void servicioCaidoMuestraVistaDeErrorSinTrazas() throws Exception {
    when(supervisionClient.listarRevisiones(null))
        .thenThrow(new SupervisionNoDisponibleException("El servicio de supervisión no está disponible.", null));

    mockMvc.perform(get("/supervision/pedidos").with(user("operador").roles("OPERADOR")))
        .andExpect(status().isServiceUnavailable())
        .andExpect(view().name("error"))
        .andExpect(model().attribute("error", "El servicio de supervisión no está disponible."));
  }
}

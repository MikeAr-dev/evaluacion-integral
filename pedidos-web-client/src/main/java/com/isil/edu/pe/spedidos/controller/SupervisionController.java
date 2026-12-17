package com.isil.edu.pe.spedidos.controller;

import com.isil.edu.pe.spedidos.client.supervision.RevisionRechazadaException;
import com.isil.edu.pe.spedidos.client.supervision.SupervisionClient;
import com.isil.edu.pe.spedidos.client.supervision.SupervisionNoDisponibleException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Locale;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Vista de supervisión de pedidos. Las reglas de revisión viven en pedidos-service;
 * aquí solo se llama al Gateway y se traducen los resultados a mensajes comprensibles.
 */
@Controller
@RequestMapping("/supervision/pedidos")
public class SupervisionController {

  private static final Set<String> ESTADOS = Set.of("PENDIENTE", "REVISADO");

  private final SupervisionClient supervisionClient;

  public SupervisionController(SupervisionClient supervisionClient) {
    this.supervisionClient = supervisionClient;
  }

  @GetMapping
  public String listar(@RequestParam(name = "estado", required = false) String estado,
                       Model model, HttpServletRequest request, HttpServletResponse response) {
    String filtro = normalizar(estado);
    model.addAttribute("estado", filtro);
    // Solo controla la visibilidad del formulario; la regla real está en SecurityConfig.
    model.addAttribute("puedeRevisar", request.isUserInRole("OPERADOR"));
    try {
      model.addAttribute("pedidos", supervisionClient.listarRevisiones(filtro));
      model.addAttribute("resumen", supervisionClient.obtenerEstadisticas());
      return "supervision-pedidos";
    } catch (SupervisionNoDisponibleException e) {
      response.setStatus(HttpStatus.SERVICE_UNAVAILABLE.value());
      model.addAttribute("error", e.getMessage());
      return "error";
    }
  }

  @PostMapping("/{id}/revisar")
  public String revisar(@PathVariable long id,
                        @RequestParam(name = "observacion", defaultValue = "") String observacion,
                        @RequestParam(name = "estado", required = false) String estado,
                        RedirectAttributes redirect) {
    String filtro = normalizar(estado);
    if (filtro != null) {
      redirect.addAttribute("estado", filtro);
    }
    try {
      supervisionClient.revisar(id, observacion);
      // PRG: éxito -> redirect -> GET.
      redirect.addFlashAttribute("exito", "Pedido #" + id + " revisado correctamente.");
    } catch (RevisionRechazadaException | SupervisionNoDisponibleException e) {
      redirect.addFlashAttribute("error", e.getMessage());
      redirect.addFlashAttribute("pedidoConError", id);
      redirect.addFlashAttribute("observacionIngresada", observacion);
    }
    return "redirect:/supervision/pedidos";
  }

  /** Solo se reenvían filtros conocidos; un valor desconocido equivale a "todos". */
  private static String normalizar(String estado) {
    if (estado == null || estado.isBlank()) {
      return null;
    }
    String e = estado.trim().toUpperCase(Locale.ROOT);
    return ESTADOS.contains(e) ? e : null;
  }
}

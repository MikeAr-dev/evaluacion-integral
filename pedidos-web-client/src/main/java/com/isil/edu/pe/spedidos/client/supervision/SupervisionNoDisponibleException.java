package com.isil.edu.pe.spedidos.client.supervision;

/** Gateway, Pedidos o Reportes no respondieron (caída, timeout o 5xx). */
public class SupervisionNoDisponibleException extends RuntimeException {
  public SupervisionNoDisponibleException(String message, Throwable cause) {
    super(message, cause);
  }
}

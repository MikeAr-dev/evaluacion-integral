package com.isil.edu.pe.pedidos.reportes.exception;

/** Pedidos rechazó la consulta por datos inválidos (por ejemplo, estado desconocido). */
public class SolicitudInvalidaException extends RuntimeException {
    public SolicitudInvalidaException(String message, Throwable cause) {
        super(message, cause);
    }
}

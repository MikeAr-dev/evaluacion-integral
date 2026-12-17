package com.isil.edu.pe.spedidos.client.supervision;

/** Pedidos rechazó la revisión (400 datos inválidos, 404 inexistente, 409 duplicada). */
public class RevisionRechazadaException extends RuntimeException {

  private final int status;

  public RevisionRechazadaException(int status, String message, Throwable cause) {
    super(message, cause);
    this.status = status;
  }

  public int getStatus() {
    return status;
  }
}

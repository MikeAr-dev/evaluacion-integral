package com.isil.pe.repository;

import com.isil.pe.controller.dto.PedidoRevisionConsultaDto;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class PedidoOperacionJdbcRepository {

  private final JdbcTemplate jdbcTemplate;

  public PedidoOperacionJdbcRepository(JdbcTemplate jdbcTemplate) {
    this.jdbcTemplate = jdbcTemplate;
  }

  public int actualizarPrecioUnitario(long pedidoId, BigDecimal nuevoPrecioUnitario) {
    String sql = "UPDATE pedido SET precio_unitario = ? WHERE id = ?";
    return jdbcTemplate.update(sql, nuevoPrecioUnitario, pedidoId);
  }

  public int recalcularTotalPedido(long pedidoId) {
    String sql = "UPDATE pedido SET total = precio_unitario * cantidad WHERE id = ?";
    return jdbcTemplate.update(sql, pedidoId);
  }

  public Optional<Boolean> obtenerEstadoRevisadoPedido(long pedidoId) {
    String sql = "SELECT revisado FROM pedido WHERE id = ?";
    try {
      Boolean revisado = jdbcTemplate.queryForObject(sql, Boolean.class, pedidoId);
      return Optional.ofNullable(revisado);
    } catch (EmptyResultDataAccessException ex) {
      return Optional.empty();
    }
  }

  public boolean existeRevisionPorPedidoId(long pedidoId) {
    String sql = "SELECT COUNT(1) FROM pedido_revision WHERE pedido_id = ?";
    Integer count = jdbcTemplate.queryForObject(sql, Integer.class, pedidoId);
    return count != null && count > 0;
  }

  public int marcarPedidoComoRevisadoCondicional(long pedidoId) {
    String sql = "UPDATE pedido SET revisado = true WHERE id = ? AND revisado = false";
    return jdbcTemplate.update(sql, pedidoId);
  }

  public int insertarPedidoRevision(long pedidoId, String observacion, LocalDateTime fechaRevision) {
    String sql = """
        INSERT INTO pedido_revision (pedido_id, observacion, fecha_revision)
        VALUES (?, ?, ?)
        """;
    return jdbcTemplate.update(sql, pedidoId, observacion, Timestamp.valueOf(fechaRevision));
  }

  public List<PedidoRevisionConsultaDto> listarRevisiones(Boolean filtroRevisado) {
    String baseSql = """
        SELECT p.id AS pedido_id,
               p.cliente,
               p.producto_codigo,
               p.total,
               p.revisado,
               pr.observacion,
               pr.fecha_revision
        FROM pedido p
        LEFT JOIN pedido_revision pr ON pr.pedido_id = p.id
        """;

    if (filtroRevisado == null) {
      String sql = baseSql + " ORDER BY p.id ASC";
      return jdbcTemplate.query(sql, (rs, rowNum) -> mapearConsulta(rs));
    }

    String sql = baseSql + " WHERE p.revisado = ? ORDER BY p.id ASC";
    return jdbcTemplate.query(sql, (rs, rowNum) -> mapearConsulta(rs), filtroRevisado);
  }

  private PedidoRevisionConsultaDto mapearConsulta(ResultSet rs) throws SQLException {
    Long pedidoId = rs.getLong("pedido_id");
    String cliente = rs.getString("cliente");
    String productoCodigo = rs.getString("producto_codigo");
    BigDecimal total = rs.getBigDecimal("total");
    boolean revisado = rs.getBoolean("revisado");
    String observacion = rs.getString("observacion");
    Timestamp fechaTs = rs.getTimestamp("fecha_revision");
    LocalDateTime fechaRevision = fechaTs != null ? fechaTs.toLocalDateTime() : null;

    return new PedidoRevisionConsultaDto(
            pedidoId,
            cliente,
            productoCodigo,
            total,
            revisado,
            observacion,
            fechaRevision
    );
  }
}
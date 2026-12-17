-- =====================================================================
-- Datos de prueba reiniciables para los casos C2–C5 (solo laboratorio).
-- Deja todos los pedidos como PENDIENTE y crea dos pedidos controlados:
-- uno pendiente y uno revisado. NO altera stock en inventario-service.
-- =====================================================================
USE pedidosdb;

DELETE FROM pedido_revision;
UPDATE pedido SET revisado = FALSE;

INSERT INTO pedido (cliente, producto_codigo, producto_nombre, precio_unitario, cantidad, total, fecha, revisado)
VALUES ('Cliente Prueba Pendiente', 'LAP-001', 'Laptop de prueba', 100.00, 1, 100.00, NOW(), FALSE),
       ('Cliente Prueba Revisado',  'MON-001', 'Monitor de prueba', 50.00, 2, 100.00, NOW(), TRUE);

INSERT INTO pedido_revision (pedido_id, observacion, fecha_revision)
SELECT MAX(id), 'Revisión inicial de prueba', NOW(6) FROM pedido WHERE cliente = 'Cliente Prueba Revisado';

SELECT p.id, p.cliente, p.revisado, r.observacion
FROM pedido p LEFT JOIN pedido_revision r ON r.pedido_id = p.id
ORDER BY p.id DESC LIMIT 5;

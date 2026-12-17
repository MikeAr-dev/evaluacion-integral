-- =====================================================================
-- Base de datos de pedidos-service · MySQL 8 · pedidosdb
-- Crea la base, usuarios de laboratorio, tablas pedido y pedido_revision
-- (núcleo PA4) y datos semilla. Idempotente: puede ejecutarse varias veces.
-- Ejecutar con un usuario administrador (por ejemplo, root).
-- =====================================================================
CREATE DATABASE IF NOT EXISTS pedidosdb
  CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE pedidosdb;

-- Usuarios de LABORATORIO (las contraseñas coinciden con los valores por defecto de application.properties)
CREATE USER IF NOT EXISTS 'spedidos_app'@'localhost' IDENTIFIED BY 'userapp_2026!';
CREATE USER IF NOT EXISTS 'spedidos_reportes'@'localhost' IDENTIFIED BY 'ReportesDemo2026!';

CREATE TABLE IF NOT EXISTS pedido (
    id              BIGINT         NOT NULL AUTO_INCREMENT PRIMARY KEY,
    cliente         VARCHAR(120)   NOT NULL,
    producto_codigo VARCHAR(30)    NOT NULL,
    producto_nombre VARCHAR(120)   NOT NULL,
    precio_unitario DECIMAL(12,2)  NOT NULL,
    cantidad        INT            NOT NULL,
    total           DECIMAL(12,2)  NOT NULL,
    fecha           DATETIME(6)    NOT NULL,
    revisado        BOOLEAN        NOT NULL DEFAULT FALSE
) ENGINE = InnoDB;

-- Si pedido ya existía sin 'revisado', se agrega (idempotente)
SET @existe := (SELECT COUNT(*) FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pedido' AND COLUMN_NAME = 'revisado');
SET @sql := IF(@existe = 0,
    'ALTER TABLE pedido ADD COLUMN revisado BOOLEAN NOT NULL DEFAULT FALSE',
    'SELECT ''revisado ya existe''');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Una sola revisión por pedido (UNIQUE + FK). fecha_revision la asigna pedidos-service.
CREATE TABLE IF NOT EXISTS pedido_revision (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    pedido_id      BIGINT       NOT NULL,
    observacion    VARCHAR(500) NOT NULL,
    fecha_revision DATETIME(6)  NOT NULL,
    CONSTRAINT pk_pedido_revision PRIMARY KEY (id),
    CONSTRAINT uq_pedido_revision_pedido UNIQUE (pedido_id),
    CONSTRAINT fk_pedido_revision_pedido FOREIGN KEY (pedido_id) REFERENCES pedido (id)
) ENGINE = InnoDB;

-- Permisos mínimos: la app lee/escribe; Reportes solo lee pedido (consultas históricas por JDBC)
GRANT SELECT, INSERT, UPDATE, DELETE ON pedidosdb.* TO 'spedidos_app'@'localhost';
GRANT SELECT ON pedidosdb.pedido TO 'spedidos_reportes'@'localhost';

-- Datos semilla (solo si pedido está vacía). Todos quedan PENDIENTE.
INSERT INTO pedido (cantidad, cliente, fecha, precio_unitario, producto_codigo, producto_nombre, total, revisado)
SELECT * FROM (
    SELECT 2 AS cantidad, 'Juan' AS cliente, NOW(6) AS fecha, 50.00 AS precio_unitario, 'PROD001' AS producto_codigo, 'Teclado Mecanico' AS producto_nombre, 100.00 AS total, FALSE AS revisado UNION ALL
    SELECT 1, 'Carlos', NOW(6), 75.50, 'PROD002', 'Mouse Gamer', 75.50, FALSE UNION ALL
    SELECT 3, 'Juan', NOW(6), 60.00, 'PROD003', 'Audifonos Bluetooth', 180.00, FALSE UNION ALL
    SELECT 1, 'Ana', NOW(6), 120.00, 'PROD004', 'Monitor 24 pulgadas', 120.00, FALSE UNION ALL
    SELECT 2, 'Carlos', NOW(6), 45.00, 'PROD005', 'Base para Laptop', 90.00, FALSE UNION ALL
    SELECT 4, 'Maria', NOW(6), 25.00, 'PROD006', 'Mousepad XXL', 100.00, FALSE UNION ALL
    SELECT 1, 'Juan', NOW(6), 350.00, 'PROD007', 'Silla Ergonomica', 350.00, FALSE UNION ALL
    SELECT 2, 'Ana', NOW(6), 80.00, 'PROD008', 'Disco Duro Externo', 160.00, FALSE
) AS datos_semilla
WHERE NOT EXISTS (SELECT 1 FROM pedido);

# Resultados de ejecución local · 2026-12-17

Entorno: Windows 11, MySQL 8.0 (`pedidosdb`), SQL Server 2025 Express (`InventarioDB`, TCP 1433), Spring Boot 4.1.1.
Servicios Spring ejecutados con Java 27.0.1.1 (compilación `release 21`); inventario-service en WildFly 41 con Java 25
(WildFly 41 no arranca la unidad de persistencia con Java 27: ByteBuddy aún no soporta ese JDK).
Los 6 proyectos se ejecutaron a la vez.

## Casos por Gateway (`http://localhost:18080`)

| Caso | Resultado | Observado |
|---|---|---|
| C1 · Registro integrado | PASS | `POST /api/v1/pedidos` (MON-001 × 2) → 201, id 16, total 1700.00 = fila en MySQL; stock MON-001 en SQL Server 20 → 18 (API y BD coinciden) |
| C1 · Stock insuficiente | PASS | cantidad 999 → 400 "Stock insuficiente. Disponible: 18…"; stock sin cambios |
| C2 · Revisión válida | PASS | Pedido 1: 201 `{pedidoId:1, revisado:true, observacion:"Conforme"}`; BD `revisado` 0→1, 1 fila en `pedido_revision` |
| C3 · Duplicado | PASS | 409 "El pedido con ID 1 ya fue revisado."; observación y cantidad de filas sin cambios |
| C4 · Observación vacía | PASS | 400 "La observación no puede estar vacía."; pedido 2 sin cambios |
| C4 · ID inexistente | PASS | 404 "No existe el pedido con ID: 999999999" |
| C4 · Estado inválido | PASS | 400 desde Reportes (antes de la corrección respondía 503) |
| C5 · Filtros y resumen | PASS | REVISADO=1, PENDIENTE=7, todos=8; resumen `{8, 1, 7, 12.5}` coherente |
| C6 · Rollback local | PASS | `PedidoRevisionIntegrationTest.debeHacerRollbackSiFallaInsertDespuesDeUpdate` (mvn test) |
| C7 · Eureka | PASS | API-GATEWAY, PEDIDOS-SERVICE, PEDIDOS-REPORTES-SERVICE en UP |
| C7 · Health | PASS | discovery, gateway, pedidos, reportes → UP; web responde (health requiere login) |
| C7 · Rutas no publicadas | PASS | `GET /api/v1/pedidos/revisiones` → 404; `POST .../reservas` → 404 y stock sin cambios |
| C7 · Inventario público | PASS | `GET /api/v1/inventario/productos` y `.../codigo/MON-001/stock` → 200, igual a SQL Server |
| Revisión vs. stock | PASS | Revisar el pedido 16 no altera stock; `fechaRevision` del 201 = la del listado |

## Vista web
- `/pedidos` carga el catálogo y stock reales desde inventario-service vía Gateway y lista el pedido 16.

## Vista web de supervisión
- `operador`: revisó el pedido 2 desde la JSP → mensaje "Pedido #2 revisado correctamente.", redirección PRG y resumen 25.00 %.
- `consulta`: ve el listado filtrado (PENDIENTE) y el resumen, sin la columna de acción.

## mvn test
- pedidos-service: 5/5 · pedidos-reportes-service: 6/6 · pedidos-web-client: 9/9 · api-gateway: 1/1.

## Correcciones hechas durante la ejecución
1. Reportes no se registraba en Eureka: su `@LoadBalanced RestClient.Builder` reemplazaba el builder por defecto y
   el cliente de Eureka intentaba resolver `localhost` como servicio. Se agregó un builder `@Primary` sin balanceo.
2. `fechaRevision` se trunca a microsegundos para que el 201 y el listado (DATETIME(6)) muestren la misma fecha.
3. Texto desactualizado en `pedidos.jsp` (mencionaba H2): ahora describe MySQL, SQL Server y el Gateway
   (se ve al reiniciar pedidos-web-client).

## Configuración de SQL Server Express usada
TCP/IP habilitado en el puerto 1433 y autenticación mixta; `01_crear_inventario.sql` ejecutado con la cuenta de Windows (sysadmin).

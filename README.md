# Sistema de Pedidos · Evaluación Integral (EI) · Revisión distribuida

Evolución del Sistema de Pedidos a microservicios: **supervisión y revisión de pedidos** con
trazabilidad local en `pedidos-service`, contratos REST, interoperabilidad Spring Boot ↔ Jakarta EE,
Eureka, API Gateway y Actuator.

> Proyecto académico para ejecución **local de laboratorio**. Usar solo datos de prueba.

## 1. Proyectos y puertos

| Proyecto | Tecnología | Puerto / context path | Eureka | Datos |
|---|---|---|---|---|
| `discovery-server` | Spring Boot · Eureka Server | 8761 | servidor | — |
| `api-gateway` | Spring Cloud Gateway MVC | **18080** | sí | — |
| `inventario-service` | Jakarta EE · WildFly | 8082 `/inventario-service` | no | SQL Server |
| `pedidos-service` | Spring Boot REST | 8085 | sí | MySQL `pedidosdb` (propietario de `pedido` y `pedido_revision`) |
| `pedidos-reportes-service` | Spring Boot REST | 8083 `/pedidos-reportes-service` | sí | Revisiones vía HTTP a Pedidos; históricos vía JDBC (deuda documentada) |
| `pedidos-web-client` | Spring MVC · JSP · Security | 8081 `/sistema-pedidos` | no | ninguno (todo por Gateway) |

```
Navegador ─► pedidos-web-client (JSP, roles, CSRF) ─┐
Postman  ───────────────────────────────────────────┴─► api-gateway :18080
                                                          ├─ lb://pedidos-service ──────► MySQL pedidosdb
                                                          │      └─ HTTP directo (reserva) ─► inventario-service ─► SQL Server
                                                          ├─ lb://pedidos-reportes-service
                                                          │      └─ RestClient lb ─► pedidos-service (GET interno de revisiones)
                                                          └─ GET catálogo/stock ─► inventario-service
Gateway · Pedidos · Reportes ──registro──► discovery-server :8761
```

## 2. Requisitos y versiones

- Java **21** (los POM declaran `java.version=21`), Maven 3.9+ (o `mvnw` de cada proyecto).
- Spring Boot 4.1.1 · Spring Cloud 2025.1.5.
- MySQL 8 con la base `pedidosdb`; SQL Server con la base de inventario; WildFly (según material de clase).
- **WildFly 41 debe ejecutarse con Java 21 o 25**: con Java 27 falla la unidad de persistencia (ByteBuddy aún no
  soporta ese JDK). Los proyectos Spring sí funcionan con Java 27.
- SQL Server Express: habilitar TCP/IP en el puerto **1433** y la autenticación **mixta** (vienen desactivados).

## 3. Bases de datos

1. **SQL Server (inventario):** `inventario-service/database/01_crear_inventario.sql`, `03_agregar_precio_catalogo.sql`; reinicio de stock: `02_reset_stock_demo.sql`.
2. **MySQL (pedidos):** ejecutar con un usuario administrador (p. ej. `root`)
   `pedidos-service/database/01_revision_pedido.sql`. Crea `pedidosdb`, los usuarios de laboratorio
   `spedidos_app` (lectura/escritura) y `spedidos_reportes` (solo `SELECT` sobre `pedido`), las tablas `pedido`
   y `pedido_revision`, agrega `pedido.revisado` si faltaba y carga 8 pedidos semilla pendientes si la tabla está
   vacía. Es idempotente.
3. **Datos controlados para C2–C5** (opcional, reinicia revisiones): `pedidos-service/database/02_datos_prueba_revision.sql`.

## 4. Variables de entorno

Los valores por defecto de los `application.properties` son credenciales **de laboratorio**; en otro entorno
definir variables y no versionar secretos.

| Variable | Proyecto | Por defecto |
|---|---|---|
| `EUREKA_URL` | gateway, pedidos, reportes | `http://localhost:8761/eureka/` |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | pedidos, reportes | MySQL local `pedidosdb` |
| `INVENTARIO_URL` | pedidos | `http://localhost:8082/inventario-service/api/inventario` |
| `INVENTARIO_ORIGIN` | gateway | `http://localhost:8082` |
| `PEDIDOS_SERVICE_URL` | reportes | `http://pedidos-service` (nombre lógico en Eureka) |
| `PEDIDOS_CONNECT_TIMEOUT_MS`, `PEDIDOS_READ_TIMEOUT_MS` | reportes | 2000 / 3000 |
| `GATEWAY_URL` | web | `http://localhost:18080` |
| `PEDIDOS_OPERADOR_PASSWORD`, `PEDIDOS_CONSULTA_PASSWORD` | web | contraseñas de laboratorio |
| `TEST_DB_URL`, `TEST_DB_USERNAME`, `TEST_DB_PASSWORD` | pruebas de pedidos | H2 en memoria |

## 5. Orden de arranque

1. MySQL y SQL Server.
2. `inventario-service` (desplegar WAR en WildFly) y `discovery-server`.
3. `pedidos-service` y `pedidos-reportes-service`.
4. `api-gateway`.
5. `pedidos-web-client`.

Cada proyecto Spring: `mvn spring-boot:run` (o `mvnw spring-boot:run`). Verificar en http://localhost:8761 que
`API-GATEWAY`, `PEDIDOS-SERVICE` y `PEDIDOS-REPORTES-SERVICE` estén **UP**.

## 6. Rutas públicas del Gateway (`baseGateway=http://localhost:18080`)

| Método | Ruta pública | Destino |
|---|---|---|
| GET, POST | `/api/v1/pedidos` | `lb://pedidos-service` |
| POST | `/api/v1/pedidos/{id}/revisiones` | `lb://pedidos-service` |
| GET | `/api/v1/reportes/**` | `lb://pedidos-reportes-service` → `/pedidos-reportes-service/api/v1/pedidos/**` |
| GET | `/api/v1/inventario/productos` | inventario (HTTP directo) |
| GET | `/api/v1/inventario/productos/codigo/{codigo}/stock` | inventario (HTTP directo) |

**No publicadas:** `GET /api/v1/pedidos/revisiones` (lectura interna que consume Reportes) y la
reserva `POST .../reservas` de Inventario (solo la invoca `pedidos-service`). El Gateway no contiene reglas de negocio.

## 7. Contratos REST nuevos

### POST `/api/v1/pedidos/{id}/revisiones` (pública)
```json
// Request
{ "observacion": "Conforme" }
// 201 Created
{ "pedidoId": 12, "revisado": true, "observacion": "Conforme", "fechaRevision": "2026-12-17T10:15:30.123" }
```
`400` ID ≤ 0, observación vacía o > 500 caracteres · `404` pedido inexistente · `409` ya revisado.
Errores en formato `ProblemDetail` (`type`, `title`, `status`, `detail`).

### GET `/api/v1/pedidos/revisiones?estado=PENDIENTE|REVISADO` (interna, pedidos-service)
```json
[ { "pedidoId": 12, "cliente": "Ana", "productoCodigo": "LAP-001", "total": 100.00,
    "revisado": true, "observacion": "Conforme", "fechaRevision": "2026-12-17T10:15:30.123" },
  { "pedidoId": 13, "cliente": "Luis", "productoCodigo": "MON-001", "total": 50.00,
    "revisado": false, "observacion": null, "fechaRevision": null } ]
```
Sin `estado` devuelve todos · `400` estado inválido.

### GET `/api/v1/reportes/revisiones?estado=...` (pública)
Reportes consulta la API de Pedidos con `RestClient` balanceado; misma estructura y filtro.
`200` · `400` estado inválido · `503` Pedidos no disponible.

### GET `/api/v1/reportes/estadisticas/revisiones` (pública)
```json
{ "totalPedidos": 10, "totalRevisados": 4, "totalPendientes": 6, "porcentajeRevisado": 40.00 }
```
`porcentajeRevisado` es 0 sin pedidos · `503` Pedidos no disponible.

## 8. Vista web de supervisión

- `GET /sistema-pedidos/supervision/pedidos?estado=` — roles `OPERADOR` y `CONSULTA`: estado, cliente, producto,
  total, observación y resumen.
- `POST /sistema-pedidos/supervision/pedidos/{id}/revisar` — solo `OPERADOR`, con token CSRF. Llama al Gateway y
  redirige (PRG); los errores 400/404/409/503 se muestran como mensajes comprensibles, sin trazas.

## 9. Decisiones de consistencia

- **Revisión (local y atómica):** en `PedidoRevisionService`, una transacción `@Transactional` ejecuta
  `UPDATE pedido SET revisado = true WHERE id = ? AND revisado = false` y luego el `INSERT` en `pedido_revision`.
  Si el INSERT falla, se revierte el UPDATE. Duplicados concurrentes: actualización condicional (0 filas → 409)
  y restricción `UNIQUE (pedido_id)`. Revisar no altera stock.
- **Registro de pedido (distribuido):** Pedidos reserva stock en Jakarta por HTTP y luego guarda en MySQL.
  `@Transactional` **no revierte la llamada HTTP remota**: si la reserva se confirma y luego falla MySQL, el stock
  queda descontado sin pedido. No se reintenta automáticamente el POST de reserva ni el de revisión tras un
  timeout (podría duplicar el efecto); el mensaje indica verificar pedidos y stock antes de repetir.
  Una compensación (devolución de stock) o Saga/Outbox queda fuera del alcance.

## 10. Pruebas

### Java (JUnit)
```
cd pedidos-service && mvn test
cd pedidos-reportes-service && mvn test
cd pedidos-web-client && mvn test
cd api-gateway && mvn test
```
- `pedidos-service/PedidoRevisionIntegrationTest`: revisión válida con commit real, rollback real forzando fallo del
  INSERT, contratos MockMvc 400 / 201→409 / 404. Usa el perfil `test` (H2 modo MySQL, esquema `schema-test.sql`);
  para usar una base MySQL **de prueba** definir `TEST_DB_URL` y credenciales (el esquema se recrea en cada ejecución).
- `pedidos-reportes-service/RevisionReporteIntegrationTest`: filtro, estadísticas, porcentaje 0, 400 y 503.
- `pedidos-web-client/SupervisionControllerTest`: roles, CSRF, PRG y mensajes de error.

### Postman
Importar `postman/EI-revision-pedidos.postman_collection.json` y `postman/EI-local.postman_environment.json`,
seleccionar el entorno **EI local** y ejecutar el Runner en orden. Cubre registro, revisión, duplicado, observación
vacía, ID inexistente, estado inválido, listados filtrados, resumen y rutas no publicadas; la carpeta
*Diagnóstico* revisa health y Eureka. Cada ejecución crea un pedido nuevo (consume 1 unidad de stock).

## 11. Limitaciones

- Las consultas históricas de Reportes (por cliente, resumen, productos) siguen leyendo MySQL por JDBC: deuda técnica documentada.
- `inventario-service` y `pedidos-web-client` no se registran en Eureka (permitido por la EI).
- `/actuator/health` de `pedidos-web-client` requiere iniciar sesión (formLogin).
- Sin compensación automática si falla MySQL después de una reserva confirmada.
- Fuera de alcance: .NET, Docker, Kubernetes, Kafka, Saga/Outbox, OAuth/JWT.

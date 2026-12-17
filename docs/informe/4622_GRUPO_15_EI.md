# Evaluación Integral · Sistema de Pedidos distribuido

**Curso:** Desarrollo de Aplicaciones Empresariales Avanzado · Sección 4622
**Grupo:** 15 (integrante único)
**Evaluación:** Evaluación Integral (EI) · Revisión distribuida de pedidos
**Integrante:** [COMPLETAR: Apellidos y nombres] · Código [COMPLETAR]
**Modalidad:** Desarrollo individual, autorizado por el docente [COMPLETAR: fecha o medio de autorización]
**Docente:** [COMPLETAR]
**Fecha de entrega:** [COMPLETAR]

---

## 1. Datos de entrega

| Dato | Valor |
|---|---|
| Repositorio | https://github.com/MikeAr-dev/evaluacion-integral |
| Rama evaluada | `feature/ei-grupo-15` |
| Hash inicial (ZIP base S15) | [COMPLETAR] |
| Hash final | [COMPLETAR] |
| Video | [COMPLETAR: URL, video no listado] |

## 2. Objetivo

Evolucionar el Sistema de Pedidos hacia una solución distribuida de **supervisión y revisión de pedidos**. La solución
preserva la trazabilidad local en el servicio propietario de los datos, expone contratos REST y demuestra la
interoperabilidad entre Spring Boot y Jakarta EE, usando Eureka, API Gateway, Actuator, clientes HTTP y pruebas
reproducibles.

## 3. Continuidad PA1–PA4

| Antecedente | Aplicación en la EI |
|---|---|
| PA1 · Edición y eliminación | Se conserva el dominio Pedidos/Inventario y sus reglas (cliente, producto y cantidad válidos; precio y stock tomados de Inventario). No se repite el CRUD. |
| PA2 · Anulación trazable | Se reconoce la devolución de stock como operación remota y el límite de las transacciones entre servicios: una reserva confirmada en Jakarta no se revierte con `@Transactional` (sección 7.2). No se reimplementa la anulación. |
| PA3 · Consulta y supervisión | Se reutilizan las vistas MVC/JSP, la seguridad con roles (`OPERADOR`, `CONSULTA`), CSRF y la separación por capas de `pedidos-web-client`. |
| PA4 · Revisión y trazabilidad | La revisión transaccional se migra al servicio propietario (`pedidos-service`) y se consume mediante contratos HTTP desde Reportes y Web. |

## 4. Arquitectura

### 4.1 Arquitectura inicial (base S15)

```mermaid
flowchart LR
    U[Navegador] --> W["pedidos-web-client<br/>Spring MVC/JSP · 8081"]
    PM[Postman] --> GW
    W --> GW["api-gateway<br/>Gateway MVC · 18080"]
    GW -- "lb · /api/v1/pedidos/** GET/POST" --> P["pedidos-service<br/>Spring REST · 8085"]
    GW -- "lb · /api/v1/reportes/** → /pedidos-reportes-service/api/v1/pedidos/**" --> R["pedidos-reportes-service<br/>Spring REST · 8083"]
    GW -- "GET catálogo y stock" --> I["inventario-service<br/>Jakarta EE · WildFly · 8082"]
    P -- "HTTP directo · reserva" --> I
    P --> MY[("MySQL · pedidosdb")]
    R -- "JDBC (lectura)" --> MY
    I --> SS[("SQL Server · InventarioDB")]
    GW -. registro .-> E["discovery-server<br/>Eureka · 8761"]
    P -. registro .-> E
    R -. registro .-> E
```

En la base S15 no existía revisión de pedidos y Reportes leía todo directamente de MySQL.

### 4.2 Arquitectura final

```mermaid
flowchart LR
    U[Navegador] --> W["pedidos-web-client · 8081<br/>JSP · roles · CSRF<br/>/supervision/pedidos"]
    PM[Postman · baseGateway] --> GW
    W -- "todas las llamadas de negocio" --> GW["api-gateway · 18080<br/>sin reglas de negocio"]

    GW -- "lb · GET/POST /api/v1/pedidos" --> P
    GW -- "lb · POST /api/v1/pedidos/{id}/revisiones" --> P["pedidos-service · 8085<br/>propietario de pedido y pedido_revision"]
    GW -- "lb · GET /api/v1/reportes/** (rewrite)" --> R["pedidos-reportes-service · 8083"]
    GW -- "GET /api/v1/inventario/productos y .../stock" --> I["inventario-service · 8082<br/>Jakarta EE · WildFly"]

    R -- "RestClient lb · GET /api/v1/pedidos/revisiones (interno)" --> P
    R -.->|"JDBC solo históricos (deuda documentada)"| MY
    P -- "HTTP directo configurable · POST reserva (no publicada)" --> I
    P -- "@Transactional local" --> MY[("MySQL · pedidosdb<br/>pedido · pedido_revision")]
    I --> SS[("SQL Server · InventarioDB")]

    GW -. UP .-> E["discovery-server · Eureka 8761"]
    P -. UP .-> E
    R -. UP .-> E
```

**Rutas no publicadas en el Gateway:** `GET /api/v1/pedidos/revisiones` (lectura interna) y `POST .../reservas` de
Inventario. Ambas responden 404 a través del Gateway.

### 4.3 Propiedad de datos y puertos

| Componente | Puerto / contexto | Eureka | Datos que gestiona |
|---|---|---|---|
| discovery-server | 8761 | servidor | — |
| api-gateway | 18080 | sí | — |
| pedidos-service | 8085 | sí | MySQL: `pedido`, `pedido_revision` (único escritor) |
| pedidos-reportes-service | 8083 `/pedidos-reportes-service` | sí | Revisiones vía HTTP; históricos por JDBC de solo lectura |
| inventario-service | 8082 `/inventario-service` | no | SQL Server: `producto_inventario` |
| pedidos-web-client | 8081 `/sistema-pedidos` | no | Ninguno (consume el Gateway) |

### 4.4 Flujos principales

1. **Registro:** Web/Postman → Gateway → Pedidos → reserva HTTP en Inventario (SQL Server) → `save` en MySQL.
2. **Revisión:** Web/Postman → Gateway → `POST /api/v1/pedidos/{id}/revisiones` → transacción local en MySQL.
3. **Consulta y resumen:** Web/Postman → Gateway → Reportes → `RestClient` balanceado → Pedidos (`GET` interno) → DTO.

## 5. Resumen de cambios por proyecto

| Proyecto | Cambios |
|---|---|
| **pedidos-service** | Núcleo PA4: `PedidoRevisionService` (validaciones, UPDATE condicional, INSERT y transacción atómica), `PedidoOperacionJdbcRepository` (JDBC parametrizado), `PedidoApiController` (`POST /{id}/revisiones`, `GET /revisiones`), `PedidoApiAdvice` (400/404/409 como `ProblemDetail`), DTOs `CrearRevisionRequest`, `RevisionPedidoResponse` y `PedidoRevisionConsultaDto`. Script `database/01_revision_pedido.sql`, perfil de prueba H2 y `PedidoRevisionIntegrationTest`. |
| **pedidos-reportes-service** | `PedidosServiceClient` (RestClient hacia Pedidos; 400 → 400, caída o timeout → 503), `PedidosClientConfig` (builder `@LoadBalanced`, builder `@Primary` para Eureka y timeouts configurables), `RevisionReporteService` (listado y estadísticas), endpoints `/revisiones` y `/estadisticas/revisiones`, `ApiExceptionHandler`. Se conservan las rutas previas. |
| **api-gateway** | `application.yml`: ruta específica `POST /api/v1/pedidos/{id}/revisiones`, se mantiene `GET/POST /api/v1/pedidos` y el rewrite de Reportes. La lectura interna de revisiones deja de estar publicada. |
| **pedidos-web-client** | `SupervisionController` (`GET /supervision/pedidos`, `POST /supervision/pedidos/{id}/revisar` con PRG), `SupervisionRestClient` y DTOs con getters JavaBean (Lombok), vista `supervision-pedidos.jsp`, reglas de rol en `SecurityConfig`, enlace desde `pedidos.jsp`, `SupervisionControllerTest`. |
| **inventario-service** | Sin cambios de código. Se configuró SQL Server (TCP 1433, autenticación mixta) y se ejecutó `01_crear_inventario.sql`. |
| **discovery-server** | Sin cambios. |
| **Raíz del repositorio** | `README.md`, colección y entorno de Postman (`postman/`), resultados de ejecución (`docs/`), `.gitignore`. |

**Origen del código PA4 reutilizado.** Base: ZIP S15 entregados por el docente (commit inicial [COMPLETAR hash]).
Núcleo de revisión: [COMPLETAR: "implementado nuevo en la EI" o "adaptado de mi PA4 (repositorio/commit …)"].
Cambios nuevos respecto de ese origen: migración a `pedidos-service`, contratos HTTP para Reportes y Web, validación
de longitud, protección ante concurrencia y pruebas de integración.

## 6. Contratos REST

### 6.1 `POST /api/v1/pedidos/{id}/revisiones` (pública por Gateway)

```json
// Request
{ "observacion": "Conforme" }

// 201 Created
{ "pedidoId": 16, "revisado": true, "observacion": "Conforme", "fechaRevision": "2026-12-17T12:23:22.212847" }
```

| Código | Condición |
|---|---|
| 201 | Revisión registrada |
| 400 | ID ≤ 0, observación vacía o de más de 500 caracteres, JSON inválido |
| 404 | Pedido inexistente |
| 409 | Pedido ya revisado (incluye concurrencia) |

### 6.2 `GET /api/v1/pedidos/revisiones?estado=` (interna de pedidos-service)

Filtro `PENDIENTE`, `REVISADO` o sin filtro (todos). Devuelve una lista de DTO con `pedidoId`, `cliente`,
`productoCodigo`, `total`, `revisado`, `observacion` y `fechaRevision`; estos dos últimos son `null` cuando el pedido
está pendiente. Responde 200 con la lista o 400 si el estado es inválido.

### 6.3 `GET /api/v1/reportes/revisiones?estado=` (pública)

El Gateway la reescribe a `/pedidos-reportes-service/api/v1/pedidos/revisiones`. Reportes consulta la API de Pedidos
mediante `RestClient` y devuelve el mismo filtro y la misma estructura. Responde 200, 400 o 503 si Pedidos no está
disponible.

### 6.4 `GET /api/v1/reportes/estadisticas/revisiones` (pública)

```json
{ "totalPedidos": 8, "totalRevisados": 1, "totalPendientes": 7, "porcentajeRevisado": 12.5 }
```

Se calcula en el Service a partir de la API de Pedidos sin filtro. `porcentajeRevisado` vale 0 si no hay pedidos.
Responde 200, o 503 si Pedidos no está disponible.

Todos los errores usan el formato `ProblemDetail` (`type`, `title`, `status`, `detail`), sin trazas técnicas.

## 7. Decisiones técnicas y consistencia

### 7.1 Revisión: transacción local atómica

En `PedidoRevisionService.registrarRevision`, dentro de una sola transacción `@Transactional`:

1. Se valida el ID positivo y la observación no vacía (400) y la existencia del pedido (404).
2. `UPDATE pedido SET revisado = true WHERE id = ? AND revisado = false`. Si afecta 0 filas, el pedido ya fue revisado
   o hubo una revisión concurrente, y se responde 409.
3. `INSERT INTO pedido_revision (...)`. La restricción `UNIQUE (pedido_id)` es la segunda barrera contra duplicados.
   Si el INSERT falla, la excepción revierte el UPDATE.

Revisar no modifica el stock. La prueba C6 fuerza un fallo del INSERT después del UPDATE y comprueba que se conserva
`revisado = false` y que no queda ninguna fila nueva.

### 7.2 Registro: límite de la transacción frente a la llamada remota

Al registrar, Pedidos reserva stock en Jakarta por HTTP y luego guarda en MySQL. `@Transactional` solo controla MySQL:
**no revierte la reserva remota**. Si la reserva se confirma y después falla MySQL, el stock queda descontado en SQL
Server sin un pedido asociado.

| Riesgo | Tratamiento en la EI |
|---|---|
| Reserva confirmada y fallo posterior de MySQL | Se documenta como inconsistencia posible; la respuesta pide verificar antes de repetir. |
| Timeout en la reserva o la revisión | No se reintenta automáticamente el POST, porque podría duplicar el efecto. |
| Mitigaciones futuras | Compensación (devolver stock), Saga u Outbox, todas fuera del alcance obligatorio. |

### 7.3 Análisis de consistencia MySQL ↔ SQL Server (observado)

En C1 se registró el pedido 16 (MON-001 × 2). El total persistido en MySQL fue 1700.00 y el stock en SQL Server pasó
de 20 a 18, con el mismo valor expuesto por la API pública de stock. Con 999 unidades, Inventario rechazó la reserva
(400 por stock insuficiente) y ninguna de las dos bases cambió. La revisión posterior del pedido 16 no alteró el stock.

### 7.4 Otras decisiones

- **Desacoplamiento de Reportes:** las revisiones se obtienen solo por la API de Pedidos, sin leer las tablas de
  revisión. Las lecturas históricas por JDBC se mantienen como deuda técnica documentada.
- **Gateway sin lógica:** solo enruta, reescribe rutas y aplica timeouts. Las URLs y los timeouts son configurables
  mediante variables de entorno.
- **Web:** no accede a MySQL ni modifica el inventario; las reglas de revisión no se duplican en JSP.

## 8. Matriz de casos C1–C7

Datos de prueba conocidos y `baseGateway = http://localhost:18080`.

| Caso | Esperado | Observado | Resultado | Evidencia |
|---|---|---|---|---|
| C1 · Registro integrado | 201; ID y total iguales en MySQL; stock descontado en SQL Server | 201, pedido 16, total 1700.00 igual en MySQL; stock MON-001 de 20 a 18 (API = SQL Server). Con stock insuficiente: 400, sin cambios | PASS | [CAPTURA: respuesta 201 + SELECT MySQL + stock antes/después en SQL Server] |
| C2 · Revisión válida | 201; bandera y fila única; JSP y Reportes con el mismo ID | Pedido 1: 201 y `revisado` de 0 a 1, 1 fila. Pedido 2 revisado desde la JSP con PRG y mensaje de éxito | PASS | [CAPTURA: Postman 201 + SELECT + JSP] |
| C3 · Revisión duplicada | 409; observación y filas sin cambios | 409 "El pedido con ID 1 ya fue revisado."; sigue 1 fila con "Conforme" | PASS | [CAPTURA: Postman 409 + SELECT] |
| C4 · Validaciones | 400 por observación vacía, 404 por ID inexistente, 400 por estado inválido; sin cambios parciales | 400 / 404 / 400; pedido 2 sin cambios | PASS | [CAPTURA: Postman de los tres casos] |
| C5 · Contrato de consulta | 200; filtros, totales y porcentaje correctos | REVISADO = 1, PENDIENTE = 7, todos = 8; resumen {8, 1, 7, 12.5} | PASS | [CAPTURA: listados filtrados + resumen] |
| C6 · Rollback local | Fallo forzado en el INSERT tras el UPDATE: estado inicial conservado | Test de integración en verde: `revisado = false` y 0 filas | PASS | [CAPTURA: `mvn test` en pedidos-service] |
| C7 · Descubrimiento y balanceo | Gateway, Pedidos y Reportes UP; APIs por Gateway; health de las 5 apps Spring; stock público; reserva no publicada | 3 instancias UP en Eureka; health UP; catálogo y stock por Gateway = SQL Server; reserva y lectura interna dan 404 | PASS | [CAPTURA: panel de Eureka + health + 404] |

## 9. Pruebas automatizadas

### 9.1 Postman

La colección `postman/EI-revision-pedidos.postman_collection.json` y el entorno `EI local` usan
`{{baseGateway}}` y variables encadenadas (`pedidoId`, `stockAntes`).

| # | Solicitud | Aserciones principales |
|---|---|---|
| 00 | Stock antes | 200, stock suficiente |
| 01 | C1 Registro | 201, total = precio × cantidad |
| 02 | Stock después | stock = antes − cantidad |
| 03 | C2 Revisión válida | 201, campos del contrato |
| 04 | C3 Duplicado | 409 |
| 05 | C4 Observación vacía | 400 y mensaje |
| 06 | C4 ID inexistente | 404 |
| 07 | C4 Estado inválido | 400 (no 503) |
| 08 | C5 Listado REVISADO | todos revisados; incluye el pedido con su observación |
| 09 | C5 Listado PENDIENTE | todos pendientes con nulos; excluye el revisado |
| 10 | C5 Resumen | totales = listados; porcentaje correcto |
| 11–12 | C7 Rutas no publicadas | 404/405 |
| Diagnóstico | Health ×4 y Eureka | UP; 3 aplicaciones registradas |

[CAPTURA: resultado del Runner]

### 9.2 JUnit (`mvn test`)

| Proyecto | Pruebas nuevas | Resultado |
|---|---|---|
| pedidos-service | Revisión válida con commit real; rollback real (fallo forzado del INSERT); MockMvc 400 por observación vacía; MockMvc 201→409; MockMvc 404 y estado inválido | 5/5 |
| pedidos-reportes-service | Filtro por estado; estadísticas; porcentaje 0; 400 propagado; 503 por dependencia caída | 6/6 (incluye `contextLoads`) |
| pedidos-web-client | Rol CONSULTA sin permiso de revisar; CSRF obligatorio; PRG; mensaje 409; vista de error 503 | 9/9 (incluye pruebas previas) |
| api-gateway | Carga del contexto | 1/1 |

Las pruebas de pedidos-service usan una base aislada (perfil `test`, H2 en modo MySQL, configurable a una base MySQL de
prueba con `TEST_DB_URL`) y nunca datos de producción.

[CAPTURA: `BUILD SUCCESS` de cada proyecto]

## 10. Matriz individual

| Componente / tarea | Archivos o rutas | Commit | Prueba realizada | Minuto del video |
|---|---|---|---|---|
| Revisión transaccional (PA4) en Pedidos | `pedidos-service/.../service/PedidoRevisionService.java`, `repository/PedidoOperacionJdbcRepository.java`, `controller/PedidoApiController.java` | [COMPLETAR] | C2, C3, C4, C6; `PedidoRevisionIntegrationTest` | [COMPLETAR] |
| Script de migración y datos de prueba | `pedidos-service/database/*.sql` | [COMPLETAR] | Ejecución sobre MySQL 8 | [COMPLETAR] |
| Contratos de Reportes y cliente HTTP | `pedidos-reportes-service/.../client/PedidosServiceClient.java`, `config/PedidosClientConfig.java`, `service/RevisionReporteService.java` | [COMPLETAR] | C4 (estado inválido), C5; `RevisionReporteIntegrationTest` | [COMPLETAR] |
| Rutas del Gateway | `api-gateway/src/main/resources/application.yml` | [COMPLETAR] | C7 (rutas publicadas y no publicadas) | [COMPLETAR] |
| Vista de supervisión JSP | `pedidos-web-client/.../controller/SupervisionController.java`, `client/supervision/*`, `views/supervision-pedidos.jsp`, `config/SecurityConfig.java` | [COMPLETAR] | C2 por JSP; roles y CSRF; `SupervisionControllerTest` | [COMPLETAR] |
| Integración con Jakarta / SQL Server | `inventario-service/database/01_crear_inventario.sql`, configuración de SQL Server | [COMPLETAR] | C1 (stock antes y después) | [COMPLETAR] |
| Pruebas y documentación | `postman/*`, `README.md`, `docs/*` | [COMPLETAR] | Runner de Postman, `mvn test` | [COMPLETAR] |

## 11. Incidencias encontradas durante la ejecución

| Incidencia | Causa | Solución |
|---|---|---|
| Reportes no se registraba en Eureka | El `RestClient.Builder` `@LoadBalanced` reemplazaba al builder por defecto y el cliente de Eureka intentaba resolver `localhost` como servicio | Builder `@Primary` sin balanceo y uso explícito del builder balanceado para Pedidos |
| Estado inválido respondía 503 en Reportes | Todo `RestClientException` se trataba como caída | 4xx de Pedidos → 400; caída o timeout → 503 |
| `fechaRevision` distinta entre el 201 y el listado | Java genera nanosegundos y `DATETIME(6)` guarda microsegundos | Truncar a microsegundos antes de guardar |
| La lectura interna estaba publicada en el Gateway | La ruta comodín `/api/v1/pedidos/**` | Rutas específicas por método |
| El cliente web no compilaba con JDK ≥ 23 | javac ya no ejecuta Lombok si no está declarado | `annotationProcessorPaths` en el `pom.xml` |
| WildFly 41 fallaba con Java 27 | ByteBuddy (Hibernate) aún no soporta ese JDK | Ejecutar Inventario con Java 21 o 25 |

## 12. Conclusiones

1. Trasladar la revisión al servicio propietario permite garantizar la integridad con una transacción local
   (UPDATE condicional + UNIQUE + rollback), sin transacciones distribuidas.
2. Consumir las revisiones por contrato HTTP desacopla Reportes del esquema de Pedidos; el costo es una dependencia
   en tiempo de ejecución, que se gestiona con timeouts y un 503 explícito.
3. El Gateway centraliza el acceso público y permite ocultar operaciones internas (lectura de revisiones, reserva de
   stock) sin cambiar los servicios.
4. La interoperabilidad entre Spring Boot y Jakarta EE por HTTP/JSON funciona con DTO independientes. La consistencia
   entre MySQL y SQL Server no es atómica y debe documentarse y gestionarse explícitamente.
5. Las pruebas reproducibles (JUnit con base aislada y Postman con aserciones) detectaron errores reales que no eran
   visibles solo leyendo el código.

## 13. Limitaciones

- Las consultas históricas de Reportes siguen leyendo MySQL por JDBC (deuda técnica documentada).
- No hay compensación automática si MySQL falla después de una reserva confirmada.
- Inventario y Web no se registran en Eureka (permitido por la EI).
- El health de `pedidos-web-client` requiere iniciar sesión.
- Ejecución local de laboratorio con credenciales de demostración. Fuera de alcance: .NET, Docker, Kubernetes, Kafka,
  Saga/Outbox y OAuth/JWT.

## 14. Referencias

Eclipse Foundation. (s. f.). *Jakarta EE Platform 11*. https://jakarta.ee/specifications/platform/11/

Microsoft. (s. f.). *Documentación de SQL Server*. https://learn.microsoft.com/es-es/sql/sql-server/

Oracle. (s. f.). *MySQL 8.0 reference manual*. https://dev.mysql.com/doc/refman/8.0/en/

Postman. (s. f.). *Postman learning center*. https://learning.postman.com/docs/

Spring. (s. f.-a). *Spring Boot reference documentation*. https://docs.spring.io/spring-boot/

Spring. (s. f.-b). *Spring Cloud Gateway: Server Web MVC*. https://docs.spring.io/spring-cloud-gateway/reference/spring-cloud-gateway-server-webmvc.html

Spring. (s. f.-c). *Spring Cloud Netflix: Service discovery with Eureka*. https://docs.spring.io/spring-cloud-netflix/reference/

Spring. (s. f.-d). *Spring Framework reference: REST clients*. https://docs.spring.io/spring-framework/reference/integration/rest-clients.html

WildFly. (s. f.). *WildFly documentation*. https://docs.wildfly.org/

---

## Anexo A · Capturas a insertar

| # | Captura | Sección |
|---|---|---|
| A1 | Panel de Eureka con API-GATEWAY, PEDIDOS-SERVICE y PEDIDOS-REPORTES-SERVICE en UP | 8 (C7) |
| A2 | `/actuator/health` de las 5 aplicaciones Spring | 8 (C7) |
| A3 | Postman: registro 201 + stock antes y después + SELECT en MySQL y SQL Server | 8 (C1) |
| A4 | Postman: revisión 201, duplicado 409, observación vacía 400, ID inexistente 404, estado inválido 400 | 8 (C2–C4) |
| A5 | Listados filtrados y resumen | 8 (C5) |
| A6 | JSP de supervisión: operador antes y después de revisar; vista del rol consulta | 8 (C2) |
| A7 | Gateway: 404 en la lectura interna y en la reserva | 8 (C7) |
| A8 | Resultado del Runner de Postman | 9.1 |
| A9 | `mvn test` con `BUILD SUCCESS` en los 4 proyectos | 9.2 |
| A10 | Historial de commits de la rama evaluada | 1 y 10 |

<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>

<!doctype html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Supervisión de Pedidos - ISIL</title>
    <c:url var="cssUrl" value="/assets/css/app.css"/>
    <link rel="stylesheet" href="${cssUrl}">
</head>
<body>
<div class="contenedor">
    <header class="cabecera">
        <div>
            <p class="eyebrow">Spring MVC → API Gateway → Pedidos / Reportes</p>
            <h1>Supervisión de pedidos</h1>
            <p class="subtitulo">
                Las revisiones se registran en pedidos-service; el listado y el resumen provienen de pedidos-reportes-service.
            </p>
        </div>

        <div class="acciones-cabecera">
            <c:url var="pedidosUrl" value="/pedidos"/>
            <a href="${pedidosUrl}" class="boton-link boton-link-secundario">
                <span aria-hidden="true">←</span>
                Volver a pedidos
            </a>

            <c:url var="logoutUrl" value="/logout"/>
            <form method="post" action="${logoutUrl}">
                <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
                <button type="submit">Cerrar sesión</button>
            </form>
        </div>
    </header>

    <c:if test="${not empty exito}">
        <div class="alerta exito"><c:out value="${exito}"/></div>
    </c:if>
    <c:if test="${not empty error}">
        <div class="alerta error"><c:out value="${error}"/></div>
    </c:if>

    <section class="tarjeta">
        <h2>Resumen de revisión</h2>
        <div class="tabla-scroll">
            <table>
                <thead>
                <tr>
                    <th>Total pedidos</th>
                    <th>Revisados</th>
                    <th>Pendientes</th>
                    <th>% revisado</th>
                </tr>
                </thead>
                <tbody>
                <tr>
                    <td><c:out value="${resumen.totalPedidos}"/></td>
                    <td><c:out value="${resumen.totalRevisados}"/></td>
                    <td><c:out value="${resumen.totalPendientes}"/></td>
                    <td>
                        <fmt:formatNumber value="${resumen.porcentajeRevisado}"
                                          minFractionDigits="2" maxFractionDigits="2"/> %
                    </td>
                </tr>
                </tbody>
            </table>
        </div>
    </section>

    <section class="tarjeta">
        <h2>Pedidos</h2>

        <c:url var="supervisionUrl" value="/supervision/pedidos"/>
        <form method="get" action="${supervisionUrl}">
            <label>
                Estado
                <select name="estado">
                    <option value="" ${empty estado ? 'selected' : ''}>Todos</option>
                    <option value="PENDIENTE" ${estado eq 'PENDIENTE' ? 'selected' : ''}>Pendientes</option>
                    <option value="REVISADO" ${estado eq 'REVISADO' ? 'selected' : ''}>Revisados</option>
                </select>
            </label>
            <p><button type="submit">Filtrar</button></p>
        </form>

        <div class="tabla-scroll">
            <table>
                <thead>
                <tr>
                    <th>ID</th>
                    <th>Estado</th>
                    <th>Cliente</th>
                    <th>Producto</th>
                    <th>Total</th>
                    <th>Observación</th>
                    <th>Fecha revisión</th>
                    <c:if test="${puedeRevisar}">
                        <th>Acción</th>
                    </c:if>
                </tr>
                </thead>
                <tbody>
                <c:forEach var="pedido" items="${pedidos}">
                    <tr>
                        <td><c:out value="${pedido.pedidoId}"/></td>
                        <td>
                            <c:choose>
                                <c:when test="${pedido.revisado}">Revisado</c:when>
                                <c:otherwise>Pendiente</c:otherwise>
                            </c:choose>
                        </td>
                        <td><c:out value="${pedido.cliente}"/></td>
                        <td><c:out value="${pedido.productoCodigo}"/></td>
                        <td>
                            S/ <fmt:formatNumber value="${pedido.total}"
                                                 minFractionDigits="2" maxFractionDigits="2"/>
                        </td>
                        <td><c:out value="${pedido.observacion}" default="—"/></td>
                        <td><c:out value="${pedido.fechaRevision}" default="—"/></td>
                        <c:if test="${puedeRevisar}">
                            <td>
                                <c:if test="${not pedido.revisado}">
                                    <c:url var="revisarUrl" value="/supervision/pedidos/${pedido.pedidoId}/revisar"/>
                                    <form method="post" action="${revisarUrl}">
                                        <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
                                        <input type="hidden" name="estado" value="${fn:escapeXml(estado)}">
                                        <input name="observacion"
                                               required
                                               maxlength="500"
                                               placeholder="Ej. Conforme"
                                               value="${pedidoConError eq pedido.pedidoId ? fn:escapeXml(observacionIngresada) : ''}">
                                        <button type="submit">Revisar</button>
                                    </form>
                                </c:if>
                            </td>
                        </c:if>
                    </tr>
                </c:forEach>

                <c:if test="${empty pedidos}">
                    <tr>
                        <td colspan="8" class="sin-datos">No hay pedidos para el filtro seleccionado.</td>
                    </tr>
                </c:if>
                </tbody>
            </table>
        </div>
    </section>
</div>
</body>
</html>

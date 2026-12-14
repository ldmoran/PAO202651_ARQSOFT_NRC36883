<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="eb" uri="https://eurekabank.example/tags" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<t:layout titulo="${titulo}" seccion="${seccion}">
    <div class="pagina-cabecera"><div><h1>Pagos QR</h1><p>Anular un pago devuelve el dinero al cliente y descuenta al comercio. Queda registrado en la auditoría.</p></div><a class="boton secundario pequeno" href="${ctx}/admin">Volver</a></div>
    <section class="tarjeta">
        <c:choose>
            <c:when test="${empty pagos}"><p class="vacio">Aún no hay pagos.</p></c:when>
            <c:otherwise>
                <div class="tabla-caja"><table class="tabla">
                    <thead><tr><th>Fecha</th><th>Cliente</th><th>Comercio</th><th class="der">Importe</th><th>Estado</th><th>Acción</th></tr></thead>
                    <tbody>
                    <c:forEach items="${pagos}" var="p">
                        <tr>
                            <td><c:out value="${eb:fechaHora(p.fecha)}"/><div class="suave pequeno"><c:out value="${p.referencia}"/></div></td>
                            <td><c:out value="${p.clienteNombre}"/></td>
                            <td><c:out value="${p.establecimiento}"/></td>
                            <td class="der"><c:out value="${eb:dinero(p.importe, p.moneda)}"/></td>
                            <td><span class="insignia ${p.completado ? 'ok' : 'alerta'}"><c:out value="${p.estado}"/></span>
                                <c:if test="${not empty p.motivoAnulacion}"><div class="suave pequeno"><c:out value="${p.motivoAnulacion}"/></div></c:if></td>
                            <td>
                                <c:if test="${p.completado}">
                                    <form class="en-linea" method="post" action="${ctx}/admin/pagos/anular" data-una-vez>
                                        <input type="hidden" name="_csrf" value="${sessionScope.csrf}"><input type="hidden" name="ref" value="${p.referencia}">
                                        <input name="motivo" maxlength="160" placeholder="Motivo" required aria-label="Motivo de la anulación">
                                        <button class="boton peligro pequeno" type="submit" data-confirmar="Se devolverá el dinero al cliente. ¿Anular este pago?">Anular</button>
                                    </form>
                                </c:if>
                            </td>
                        </tr>
                    </c:forEach>
                    </tbody>
                </table></div>
            </c:otherwise>
        </c:choose>
    </section>
</t:layout>

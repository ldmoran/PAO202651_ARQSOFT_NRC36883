<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="eb" uri="https://eurekabank.example/tags" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<t:layout titulo="${titulo}" seccion="${seccion}">
    <div class="pagina-cabecera"><div><h1>Mis pagos QR</h1><p>Historial de sus pagos a comercios.</p></div><a class="boton pequeno" href="${ctx}/pagos/qr">Nuevo pago</a></div>
    <section class="tarjeta">
        <c:choose>
            <c:when test="${empty pagos}"><p class="vacio">Todavía no ha realizado pagos con QR.</p></c:when>
            <c:otherwise>
                <div class="tabla-caja"><table class="tabla">
                    <thead><tr><th>Fecha</th><th>Comercio</th><th class="ocultar-movil">Referencia</th><th class="der">Importe</th><th>Estado</th></tr></thead>
                    <tbody>
                    <c:forEach items="${pagos}" var="p">
                        <tr>
                            <td><c:out value="${eb:fechaHora(p.fecha)}"/></td>
                            <td><a href="${ctx}/pagos/comprobante?ref=${p.referencia}"><c:out value="${p.establecimiento}"/></a></td>
                            <td class="ocultar-movil"><c:out value="${p.referencia}"/></td>
                            <td class="der"><c:out value="${eb:dinero(p.importe, p.moneda)}"/></td>
                            <td><span class="insignia ${p.completado ? 'ok' : 'alerta'}"><c:out value="${p.estado}"/></span></td>
                        </tr>
                    </c:forEach>
                    </tbody>
                </table></div>
            </c:otherwise>
        </c:choose>
    </section>
</t:layout>

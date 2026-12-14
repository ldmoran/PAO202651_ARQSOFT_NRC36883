<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="eb" uri="https://eurekabank.example/tags" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<t:layout titulo="${titulo}" seccion="${seccion}">
    <div class="pagina-cabecera"><div><h1>Administración</h1><p>Gestione clientes, comercios, agencias y pagos.</p></div></div>
    <div class="rejilla cols-3">
        <a class="tarjeta enlace-tarjeta" href="${ctx}/admin/clientes"><span class="suave">Clientes</span><strong class="cifra"><c:out value="${resumen.clientes}"/></strong><span class="pequeno"><c:out value="${resumen.cuentas}"/> cuentas</span></a>
        <a class="tarjeta enlace-tarjeta" href="${ctx}/admin/establecimientos"><span class="suave">Comercios con QR</span><strong class="cifra"><c:out value="${resumen.establecimientos}"/></strong><span class="pequeno">Registrar y regenerar códigos</span></a>
        <a class="tarjeta enlace-tarjeta" href="${ctx}/admin/agencias"><span class="suave">Agencias</span><strong class="cifra"><c:out value="${resumen.agencias}"/></strong><span class="pequeno">Mapa y estado</span></a>
        <a class="tarjeta enlace-tarjeta" href="${ctx}/admin/pagos"><span class="suave">Pagos QR</span><strong class="cifra"><c:out value="${resumen.pagos}"/></strong><span class="pequeno">Total cobrado <c:out value="${eb:numero(resumen.totalPagos)}"/></span></a>
    </div>

    <section class="tarjeta" style="margin-top:22px">
        <div class="tarjeta-cabecera"><h2 style="margin:0">Últimos pagos</h2><a class="boton secundario pequeno" href="${ctx}/admin/pagos">Ver todos</a></div>
        <c:choose>
            <c:when test="${empty pagos}"><p class="vacio">Aún no hay pagos.</p></c:when>
            <c:otherwise>
                <div class="tabla-caja"><table class="tabla">
                    <thead><tr><th>Fecha</th><th>Cliente</th><th>Comercio</th><th class="der">Importe</th><th>Estado</th></tr></thead>
                    <tbody>
                    <c:forEach items="${pagos}" var="p">
                        <tr>
                            <td><c:out value="${eb:fechaHora(p.fecha)}"/></td>
                            <td><c:out value="${p.clienteNombre}"/></td>
                            <td><c:out value="${p.establecimiento}"/></td>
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

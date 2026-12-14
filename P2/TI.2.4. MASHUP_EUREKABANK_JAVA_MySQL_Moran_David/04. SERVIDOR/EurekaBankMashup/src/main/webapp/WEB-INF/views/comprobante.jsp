<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="eb" uri="https://eurekabank.example/tags" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<t:layout titulo="${titulo}" seccion="${seccion}">
    <div class="pagina-cabecera"><div><h1>Comprobante de pago</h1></div></div>
    <article class="comprobante" aria-label="Comprobante">
        <div class="estado-pago">
            <span class="insignia ${pago.completado ? 'ok' : 'alerta'}"><c:out value="${pago.estado}"/></span>
        </div>
        <div class="monto"><c:out value="${eb:dinero(pago.importe, pago.moneda)}"/></div>
        <dl class="datos">
            <dt>Referencia</dt><dd><c:out value="${pago.referencia}"/></dd>
            <dt>Fecha</dt><dd><c:out value="${eb:fechaHora(pago.fecha)}"/></dd>
            <dt>Comercio</dt><dd><c:out value="${pago.establecimiento}"/></dd>
            <dt>RUC</dt><dd><c:out value="${pago.rucEstablecimiento}"/></dd>
            <dt>Cliente</dt><dd><c:out value="${pago.clienteNombre}"/></dd>
            <dt>Cuenta de origen</dt><dd><c:out value="${pago.cuentaOrigen}"/></dd>
            <c:if test="${not empty pago.fechaAnulacion}">
                <dt>Anulado el</dt><dd><c:out value="${eb:fechaHora(pago.fechaAnulacion)}"/></dd>
                <dt>Motivo</dt><dd><c:out value="${pago.motivoAnulacion}"/></dd>
            </c:if>
        </dl>
        <div class="no-imprimir" style="display:flex;gap:10px;margin-top:18px;flex-wrap:wrap">
            <button class="boton" type="button" data-imprimir>Imprimir</button>
            <a class="boton secundario" href="${ctx}/pagos/historial">Mis pagos</a>
            <a class="boton secundario" href="${ctx}/dashboard">Ir al panel</a>
        </div>
    </article>
</t:layout>

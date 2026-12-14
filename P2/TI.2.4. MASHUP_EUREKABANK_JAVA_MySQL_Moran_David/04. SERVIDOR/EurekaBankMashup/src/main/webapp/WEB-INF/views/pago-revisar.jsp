<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="eb" uri="https://eurekabank.example/tags" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<t:layout titulo="${titulo}" seccion="${seccion}">
    <div class="pagina-cabecera"><div><h1>Confirmar pago</h1><p>Paso 3 de 3 · Revise todo. Al confirmar se descontará el importe de su cuenta.</p></div></div>
    <section class="tarjeta" style="max-width:560px" aria-labelledby="t-rev">
        <h2 id="t-rev">Resumen</h2>
        <dl class="datos">
            <dt>Comercio</dt><dd><c:out value="${revision.comercio.nombre}"/></dd>
            <dt>RUC</dt><dd><c:out value="${revision.comercio.ruc}"/></dd>
            <dt>Cuenta de origen</dt><dd><c:out value="${revision.cuenta.numero}"/></dd>
            <dt>Importe</dt><dd><b class="num"><c:out value="${eb:dinero(revision.importe, revision.cuenta.moneda)}"/></b></dd>
            <dt>Saldo actual</dt><dd><c:out value="${eb:dinero(revision.cuenta.saldo, revision.cuenta.moneda)}"/></dd>
            <dt>Saldo después</dt><dd><c:out value="${eb:dinero(revision.saldoDespues, revision.cuenta.moneda)}"/></dd>
        </dl>
        <form class="formulario" method="post" action="${ctx}/pagos/confirmar" data-una-vez style="margin-top:18px">
            <input type="hidden" name="_csrf" value="${sessionScope.csrf}">
            <input type="hidden" name="codigo" value="<c:out value='${codigo}'/>">
            <input type="hidden" name="cuenta" value="${revision.cuenta.id}">
            <input type="hidden" name="importe" value="${revision.importe.toPlainString()}">
            <input type="hidden" name="clave" value="${clave}">
            <div style="display:flex;gap:10px;flex-wrap:wrap">
                <button class="boton" type="submit">Confirmar y pagar</button>
                <a class="boton secundario" href="${ctx}/pagos/qr?codigo=<c:out value='${codigo}'/>">Cambiar datos</a>
                <a class="boton secundario" href="${ctx}/dashboard">Cancelar</a>
            </div>
        </form>
    </section>
</t:layout>

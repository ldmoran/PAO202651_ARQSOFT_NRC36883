<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="eb" uri="https://eurekabank.example/tags" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<t:layout titulo="${titulo}" seccion="${seccion}">
    <div class="pagina-cabecera"><div><h1>Pagar con QR</h1><p>Paso 2 de 3 · Elija la cuenta y el importe.</p></div></div>
    <div class="rejilla cols-2" style="align-items:start">
        <section class="tarjeta" aria-labelledby="t-com">
            <h2 id="t-com">Comercio identificado</h2>
            <dl class="datos">
                <dt>Nombre</dt><dd><c:out value="${comercio.nombre}"/></dd>
                <dt>RUC</dt><dd><c:out value="${comercio.ruc}"/></dd>
                <dt>Dirección</dt><dd><c:out value="${empty comercio.direccion ? '—' : comercio.direccion}"/></dd>
            </dl>
            <p style="margin-top:12px"><a href="${ctx}/pagos/qr">Escanear otro código</a></p>
        </section>
        <section class="tarjeta" aria-labelledby="t-pago">
            <h2 id="t-pago">Datos del pago</h2>
            <c:choose>
                <c:when test="${empty cuentas}"><p class="vacio">No tiene cuentas activas para pagar.</p></c:when>
                <c:otherwise>
                    <form class="formulario" method="post" action="${ctx}/pagos/revisar">
                        <input type="hidden" name="_csrf" value="${sessionScope.csrf}">
                        <input type="hidden" name="codigo" value="<c:out value='${codigo}'/>">
                        <div class="campo">
                            <label for="cuenta">Pagar desde</label>
                            <select id="cuenta" name="cuenta" required>
                                <c:forEach items="${cuentas}" var="c">
                                    <option value="${c.id}" <c:if test="${String.valueOf(c.id) == cuentaSel}">selected</c:if>><c:out value="${c.numero}"/> · saldo <c:out value="${eb:dinero(c.saldo, c.moneda)}"/></option>
                                </c:forEach>
                            </select>
                        </div>
                        <div class="campo">
                            <label for="importe">Importe a pagar</label>
                            <input id="importe" name="importe" type="text" inputmode="decimal" placeholder="0.00" value="<c:out value='${valorImporte}'/>" required autofocus autocomplete="off">
                        </div>
                        <div><button class="boton" type="submit">Revisar pago</button></div>
                    </form>
                </c:otherwise>
            </c:choose>
        </section>
    </div>
</t:layout>

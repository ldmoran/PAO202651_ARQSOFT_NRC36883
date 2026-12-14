<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="eb" uri="https://eurekabank.example/tags" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<t:layout titulo="${titulo}" seccion="${seccion}">
    <div class="pagina-cabecera"><div><h1>Mis cuentas</h1><p>Sus datos personales y el saldo disponible de cada cuenta.</p></div></div>
    <div class="rejilla cols-2" style="align-items:start">
        <section class="tarjeta" aria-labelledby="t-datos">
            <h2 id="t-datos">Datos del cliente</h2>
            <dl class="datos">
                <dt>Nombre</dt><dd><c:out value="${cliente.nombreCompleto}"/></dd>
                <dt>Identificación</dt><dd><c:out value="${cliente.identificacion}"/></dd>
                <dt>Correo</dt><dd><c:out value="${cliente.correo}"/></dd>
                <dt>Teléfono</dt><dd><c:out value="${empty cliente.telefono ? '—' : cliente.telefono}"/></dd>
                <dt>Usuario</dt><dd><c:out value="${sessionScope.usuario.username}"/></dd>
            </dl>
        </section>
        <section class="tarjeta" aria-labelledby="t-cuentas">
            <h2 id="t-cuentas">Cuentas</h2>
            <c:choose>
                <c:when test="${empty cuentas}"><p class="vacio">No tiene cuentas todavía.</p></c:when>
                <c:otherwise>
                    <div class="tabla-caja"><table class="tabla">
                        <thead><tr><th>Cuenta</th><th>Tipo</th><th class="der">Saldo</th><th>Estado</th></tr></thead>
                        <tbody>
                        <c:forEach items="${cuentas}" var="c">
                            <tr>
                                <td><a href="${ctx}/movimientos?cuenta=${c.id}"><c:out value="${c.numero}"/></a></td>
                                <td><c:out value="${c.tipo}"/></td>
                                <td class="der"><c:out value="${eb:dinero(c.saldo, c.moneda)}"/></td>
                                <td><span class="insignia ${c.activa ? 'ok' : 'alerta'}"><c:out value="${c.estado}"/></span></td>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table></div>
                </c:otherwise>
            </c:choose>
        </section>
    </div>
</t:layout>

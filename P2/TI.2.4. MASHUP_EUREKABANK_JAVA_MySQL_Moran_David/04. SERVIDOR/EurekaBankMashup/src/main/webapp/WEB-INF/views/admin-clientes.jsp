<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<t:layout titulo="${titulo}" seccion="${seccion}">
    <div class="pagina-cabecera"><div><h1>Clientes</h1><p>Alta de clientes con su usuario y su primera cuenta.</p></div><a class="boton secundario pequeno" href="${ctx}/admin">Volver</a></div>
    <div class="rejilla cols-2" style="align-items:start">
        <section class="tarjeta">
            <h2>Clientes registrados</h2>
            <c:choose>
                <c:when test="${empty clientes}"><p class="vacio">No hay clientes.</p></c:when>
                <c:otherwise>
                    <div class="tabla-caja"><table class="tabla">
                        <thead><tr><th>Cliente</th><th>Usuario</th><th class="der">Cuentas</th><th>Estado</th></tr></thead>
                        <tbody>
                        <c:forEach items="${clientes}" var="c">
                            <tr>
                                <td><c:out value="${c.nombreCompleto}"/><div class="suave pequeno"><c:out value="${c.identificacion}"/> · <c:out value="${c.correo}"/></div></td>
                                <td><c:out value="${c.username}"/><div class="suave pequeno"><c:out value="${c.rol}"/></div></td>
                                <td class="der"><c:out value="${c.cuentas}"/></td>
                                <td><span class="insignia ${c.activo ? 'ok' : 'alerta'}"><c:out value="${c.activo ? 'Activo' : 'Inactivo'}"/></span></td>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table></div>
                </c:otherwise>
            </c:choose>
        </section>
        <section class="tarjeta">
            <h2>Nuevo cliente</h2>
            <form class="formulario" method="post" action="${ctx}/admin/clientes" autocomplete="off" data-una-vez>
                <input type="hidden" name="_csrf" value="${sessionScope.csrf}">
                <div class="par">
                    <div class="campo"><label for="nombre">Nombres</label><input id="nombre" name="nombre" maxlength="60" value="<c:out value='${f.nombre}'/>" required></div>
                    <div class="campo"><label for="apellido">Apellidos</label><input id="apellido" name="apellido" maxlength="60" value="<c:out value='${f.apellido}'/>" required></div>
                </div>
                <div class="par">
                    <div class="campo"><label for="identificacion">Cédula / identificación</label><input id="identificacion" name="identificacion" maxlength="20" value="<c:out value='${f.identificacion}'/>" required></div>
                    <div class="campo"><label for="telefono">Teléfono</label><input id="telefono" name="telefono" maxlength="20" value="<c:out value='${f.telefono}'/>"></div>
                </div>
                <div class="campo"><label for="correo">Correo</label><input id="correo" name="correo" type="email" maxlength="120" value="<c:out value='${f.correo}'/>" required></div>
                <div class="par">
                    <div class="campo"><label for="username">Usuario</label><input id="username" name="username" maxlength="50" value="<c:out value='${f.username}'/>" required></div>
                    <div class="campo"><label for="clave">Contraseña inicial</label><input id="clave" name="clave" type="password" minlength="10" maxlength="72" autocomplete="new-password" required><span class="ayuda">Mínimo 10 caracteres.</span></div>
                </div>
                <div class="par">
                    <div class="campo"><label for="rol">Rol</label><select id="rol" name="rol"><option value="CLIENTE">Cliente</option><option value="ADMIN">Administrador</option></select></div>
                    <div class="campo"><label for="tipoCuenta">Tipo de cuenta</label><select id="tipoCuenta" name="tipoCuenta"><option value="AHORROS">Ahorros</option><option value="CORRIENTE">Corriente</option></select></div>
                </div>
                <div class="par">
                    <div class="campo"><label for="moneda">Moneda</label><select id="moneda" name="moneda"><option value="USD">USD</option><option value="EUR">EUR</option></select></div>
                    <div class="campo"><label for="deposito">Depósito inicial (opcional)</label><input id="deposito" name="deposito" inputmode="decimal" placeholder="0.00" value="<c:out value='${f.deposito}'/>"></div>
                </div>
                <div><button class="boton" type="submit">Crear cliente</button></div>
            </form>
        </section>
    </div>
</t:layout>

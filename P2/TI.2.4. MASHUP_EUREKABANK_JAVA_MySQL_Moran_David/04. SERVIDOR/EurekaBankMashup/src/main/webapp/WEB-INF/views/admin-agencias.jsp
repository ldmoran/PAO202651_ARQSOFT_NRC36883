<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<t:layout titulo="${titulo}" seccion="${seccion}">
    <div class="pagina-cabecera"><div><h1>Agencias</h1><p>Solo las agencias activas con coordenadas válidas aparecen en el mapa.</p></div><a class="boton secundario pequeno" href="${ctx}/admin">Volver</a></div>
    <div class="rejilla cols-2" style="align-items:start">
        <section class="tarjeta">
            <h2>Agencias registradas</h2>
            <c:choose>
                <c:when test="${empty agencias}"><p class="vacio">No hay agencias.</p></c:when>
                <c:otherwise>
                    <div class="tabla-caja"><table class="tabla">
                        <thead><tr><th>Agencia</th><th class="ocultar-movil">Ciudad</th><th>Estado</th><th></th></tr></thead>
                        <tbody>
                        <c:forEach items="${agencias}" var="a">
                            <tr>
                                <td><c:out value="${a.nombre}"/><div class="suave pequeno"><c:out value="${a.codigo}"/> · <c:out value="${a.direccion}"/></div></td>
                                <td class="ocultar-movil"><c:out value="${a.ciudad}"/></td>
                                <td><span class="insignia ${a.estado == 'ACTIVA' ? 'ok' : 'alerta'}"><c:out value="${a.estado}"/></span></td>
                                <td class="der">
                                    <form method="post" action="${ctx}/admin/agencias/estado" data-una-vez>
                                        <input type="hidden" name="_csrf" value="${sessionScope.csrf}"><input type="hidden" name="id" value="${a.id}"><input type="hidden" name="activa" value="${a.estado == 'ACTIVA' ? '0' : '1'}">
                                        <button class="boton secundario pequeno" type="submit"><c:out value="${a.estado == 'ACTIVA' ? 'Desactivar' : 'Activar'}"/></button>
                                    </form>
                                </td>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table></div>
                </c:otherwise>
            </c:choose>
        </section>
        <section class="tarjeta">
            <h2>Nueva agencia</h2>
            <form class="formulario" method="post" action="${ctx}/admin/agencias" autocomplete="off" data-una-vez>
                <input type="hidden" name="_csrf" value="${sessionScope.csrf}">
                <div class="par">
                    <div class="campo"><label for="codigo">Código</label><input id="codigo" name="codigo" maxlength="10" placeholder="AGE008" value="<c:out value='${f.codigo}'/>" required></div>
                    <div class="campo"><label for="nombre">Nombre</label><input id="nombre" name="nombre" maxlength="100" value="<c:out value='${f.nombre}'/>" required></div>
                </div>
                <div class="campo"><label for="direccion">Dirección</label><input id="direccion" name="direccion" maxlength="160" value="<c:out value='${f.direccion}'/>" required></div>
                <div class="par">
                    <div class="campo"><label for="ciudad">Ciudad</label><input id="ciudad" name="ciudad" maxlength="60" value="<c:out value='${f.ciudad}'/>" required></div>
                    <div class="campo"><label for="provincia">Provincia</label><input id="provincia" name="provincia" maxlength="60" value="<c:out value='${f.provincia}'/>"></div>
                </div>
                <div class="par">
                    <div class="campo"><label for="latitud">Latitud</label><input id="latitud" name="latitud" inputmode="decimal" placeholder="-0.1807" value="<c:out value='${f.latitud}'/>" required></div>
                    <div class="campo"><label for="longitud">Longitud</label><input id="longitud" name="longitud" inputmode="decimal" placeholder="-78.4678" value="<c:out value='${f.longitud}'/>" required></div>
                </div>
                <div class="par">
                    <div class="campo"><label for="telefono">Teléfono</label><input id="telefono" name="telefono" maxlength="20" value="<c:out value='${f.telefono}'/>"></div>
                    <div class="campo"><label for="correo">Correo</label><input id="correo" name="correo" type="email" maxlength="120" value="<c:out value='${f.correo}'/>"></div>
                </div>
                <div class="campo"><label for="horario">Horario</label><input id="horario" name="horario" maxlength="120" placeholder="Lun–Vie 09:00–17:00" value="<c:out value='${f.horario}'/>"></div>
                <div class="campo"><label for="servicios">Servicios</label><input id="servicios" name="servicios" maxlength="200" placeholder="Cajero, ventanilla" value="<c:out value='${f.servicios}'/>"></div>
                <div><button class="boton" type="submit">Registrar agencia</button></div>
            </form>
        </section>
    </div>
</t:layout>

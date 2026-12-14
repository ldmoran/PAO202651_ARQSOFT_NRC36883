<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="eb" uri="https://eurekabank.example/tags" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<t:layout titulo="${titulo}" seccion="${seccion}">
    <div class="pagina-cabecera"><div><h1>Comercios y códigos QR</h1><p>Cada comercio tiene una cuenta receptora y un código QR vigente. Regenerar un código invalida el anterior.</p></div><a class="boton secundario pequeno" href="${ctx}/admin">Volver</a></div>

    <section class="tarjeta" style="margin-bottom:22px">
        <h2>Registrar comercio</h2>
        <form class="formulario" method="post" action="${ctx}/admin/establecimientos" autocomplete="off" data-una-vez>
            <input type="hidden" name="_csrf" value="${sessionScope.csrf}">
            <div class="par">
                <div class="campo"><label for="nombre">Nombre comercial</label><input id="nombre" name="nombre" maxlength="100" value="<c:out value='${f.nombre}'/>" required></div>
                <div class="campo"><label for="ruc">RUC</label><input id="ruc" name="ruc" inputmode="numeric" maxlength="13" value="<c:out value='${f.ruc}'/>" required></div>
            </div>
            <div class="par">
                <div class="campo"><label for="direccion">Dirección</label><input id="direccion" name="direccion" maxlength="160" value="<c:out value='${f.direccion}'/>"></div>
                <div class="campo"><label for="telefono">Teléfono</label><input id="telefono" name="telefono" maxlength="20" value="<c:out value='${f.telefono}'/>"></div>
            </div>
            <div class="par">
                <div class="campo"><label for="correo">Correo</label><input id="correo" name="correo" type="email" maxlength="120" value="<c:out value='${f.correo}'/>"></div>
                <div class="campo"><label for="dias">Vigencia del QR (días)</label><input id="dias" name="dias" type="number" min="1" max="3650" value="365"></div>
            </div>
            <div><button class="boton" type="submit">Registrar y generar QR</button></div>
        </form>
    </section>

    <c:choose>
        <c:when test="${empty comercios}"><div class="tarjeta vacio">Aún no hay comercios.</div></c:when>
        <c:otherwise>
            <div class="rejilla cols-auto">
                <c:forEach items="${comercios}" var="e">
                    <article class="tarjeta comercio">
                        <div class="tarjeta-cabecera"><h3 style="margin:0"><c:out value="${e.nombre}"/></h3>
                            <span class="insignia ${e.estado == 'ACTIVO' ? 'ok' : 'alerta'}"><c:out value="${e.estado}"/></span></div>
                        <img class="qr-imagen" src="${ctx}/admin/establecimientos/qr?id=${e.id}" alt="Código QR de <c:out value='${e.nombre}'/>" width="220" height="220" loading="lazy">
                        <dl class="datos">
                            <dt>RUC</dt><dd><c:out value="${e.ruc}"/></dd>
                            <dt>Cuenta receptora</dt><dd><c:out value="${e.cuentaReceptora}"/></dd>
                            <dt>QR</dt><dd><c:choose><c:when test="${e.qrVigente}">Vigente hasta <c:out value="${eb:fechaHora(e.expiraQr)}"/></c:when><c:otherwise><span class="debito">Vencido o inactivo</span></c:otherwise></c:choose></dd>
                        </dl>
                        <div style="display:flex;gap:8px;flex-wrap:wrap">
                            <a class="boton secundario pequeno" href="${ctx}/admin/establecimientos/qr?id=${e.id}&amp;descargar=1">Descargar QR</a>
                            <form method="post" action="${ctx}/admin/establecimientos/regenerar" data-una-vez>
                                <input type="hidden" name="_csrf" value="${sessionScope.csrf}"><input type="hidden" name="id" value="${e.id}"><input type="hidden" name="dias" value="365">
                                <button class="boton secundario pequeno" type="submit" data-confirmar="El código actual dejará de funcionar. ¿Emitir uno nuevo?">Regenerar QR</button>
                            </form>
                            <form method="post" action="${ctx}/admin/establecimientos/estado" data-una-vez>
                                <input type="hidden" name="_csrf" value="${sessionScope.csrf}"><input type="hidden" name="id" value="${e.id}"><input type="hidden" name="activo" value="${e.estado == 'ACTIVO' ? '0' : '1'}">
                                <button class="boton ${e.estado == 'ACTIVO' ? 'peligro' : 'secundario'} pequeno" type="submit"><c:out value="${e.estado == 'ACTIVO' ? 'Deshabilitar' : 'Habilitar'}"/></button>
                            </form>
                        </div>
                    </article>
                </c:forEach>
            </div>
        </c:otherwise>
    </c:choose>
</t:layout>

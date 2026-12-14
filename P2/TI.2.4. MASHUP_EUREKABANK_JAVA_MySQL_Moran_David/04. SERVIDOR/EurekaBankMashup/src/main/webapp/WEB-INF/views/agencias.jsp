<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<t:layout titulo="${titulo}" seccion="${seccion}">
    <jsp:attribute name="extra"><script src="${ctx}/webjars/leaflet/1.9.4/dist/leaflet.js"></script><script src="${ctx}/js/mapa.js"></script></jsp:attribute>
    <jsp:body>
    <link rel="stylesheet" href="${ctx}/webjars/leaflet/1.9.4/dist/leaflet.css">
    <div class="pagina-cabecera"><div><h1>Agencias y rutas</h1><p>Encuentre la agencia más conveniente y vea cómo llegar. Su ubicación se usa solo en este navegador y no se guarda.</p></div></div>

    <div class="mapa-diseno" id="app-mapa" data-api="${ctx}/api/agencias" data-osrm="<c:out value='${osrmUrl}'/>">
        <aside class="tarjeta panel-mapa" aria-label="Agencias y opciones de ruta">
            <div class="campo">
                <label for="buscar-agencia">Buscar agencia</label>
                <input id="buscar-agencia" type="search" placeholder="Nombre, ciudad o dirección" autocomplete="off">
            </div>
            <div style="display:flex;gap:8px;flex-wrap:wrap;margin:12px 0">
                <button class="boton pequeno" type="button" id="btn-ubicacion">Usar mi ubicación</button>
                <button class="boton secundario pequeno" type="button" id="btn-elegir">Elegir en el mapa</button>
            </div>
            <p id="estado-ubicacion" class="suave pequeno" role="status" aria-live="polite">Active su ubicación o toque el mapa para marcar dónde está.</p>

            <div class="campo">
                <label for="criterio">Mostrar la ruta más…</label>
                <select id="criterio">
                    <option value="rapida">Rápida</option>
                    <option value="corta">Corta</option>
                    <option value="equilibrada">Equilibrada</option>
                    <option value="manual">Elegir yo entre las alternativas</option>
                </select>
            </div>
            <div id="rutas" aria-live="polite"></div>
            <ul id="lista-agencias" class="lista-agencias" aria-label="Lista de agencias"></ul>
        </aside>
        <div id="mapa" role="application" aria-label="Mapa de agencias"></div>
    </div>
    <noscript><p class="aviso alerta">El mapa necesita JavaScript. Las agencias también se listan en la administración.</p></noscript>
    </jsp:body>
</t:layout>

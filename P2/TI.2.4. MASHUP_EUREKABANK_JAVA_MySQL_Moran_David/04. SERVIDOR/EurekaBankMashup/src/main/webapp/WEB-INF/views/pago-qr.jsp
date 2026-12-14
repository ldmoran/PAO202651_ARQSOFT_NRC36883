<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<t:layout titulo="${titulo}" seccion="${seccion}">
    <jsp:attribute name="extra"><script src="${ctx}/webjars/html5-qrcode/2.3.8/html5-qrcode.min.js"></script><script src="${ctx}/js/qr.js"></script></jsp:attribute>
    <jsp:body>
    <div class="pagina-cabecera"><div><h1>Pagar con QR</h1><p>Escanee el código del comercio. Leerlo solo identifica al comercio: no se cobra nada hasta que usted confirme.</p></div>
        <a class="boton secundario pequeno" href="${ctx}/pagos/historial">Mis pagos</a></div>

    <div class="rejilla cols-2" style="align-items:start">
        <section class="tarjeta" aria-labelledby="t-escanear">
            <h2 id="t-escanear">1. Escanee el código</h2>
            <div id="lector" hidden></div>
            <p id="estado-lector" class="suave" role="status" aria-live="polite">Use la cámara o suba una foto del código.</p>
            <div style="display:flex;gap:10px;flex-wrap:wrap">
                <button class="boton" type="button" id="btn-camara">Usar la cámara</button>
                <button class="boton secundario" type="button" id="btn-detener" hidden>Detener cámara</button>
                <label class="boton secundario" for="archivo-qr" style="cursor:pointer">Subir imagen</label>
                <input id="archivo-qr" type="file" accept="image/*" hidden>
            </div>
            <div id="lector-archivo" hidden></div>
        </section>

        <section class="tarjeta" aria-labelledby="t-manual">
            <h2 id="t-manual">¿Sin cámara? Escriba el código</h2>
            <form class="formulario" method="get" action="${ctx}/pagos/qr">
                <div class="campo">
                    <label for="codigo">Contenido del código QR</label>
                    <input id="codigo" name="codigo" type="text" placeholder="EUREKABANK|PAY|…" autocomplete="off" spellcheck="false" required>
                    <span class="ayuda">Aparece en el código del comercio, por ejemplo <code>EUREKABANK|PAY|a3f15d8e-…</code></span>
                </div>
                <div><button class="boton" type="submit">Continuar</button></div>
            </form>
        </section>
    </div>
    </jsp:body>
</t:layout>

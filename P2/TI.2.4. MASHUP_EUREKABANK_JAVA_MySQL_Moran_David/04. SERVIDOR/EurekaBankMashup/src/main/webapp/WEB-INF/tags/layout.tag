<%@ tag description="Estructura comun de todas las paginas: cabecera, menu, avisos y pie" pageEncoding="UTF-8" body-content="scriptless" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="eb" uri="https://eurekabank.example/tags" %>
<%@ attribute name="titulo" required="true" %>
<%@ attribute name="seccion" required="false" %>
<%@ attribute name="extra" fragment="true" required="false" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <meta name="theme-color" content="#0e2a47">
    <title><c:out value="${titulo}"/> · EurekaBank</title>
    <link rel="icon" href="${ctx}/img/favicon.svg" type="image/svg+xml">
    <link rel="stylesheet" href="${ctx}/css/eurekabank.css">
    <meta name="csrf-token" content="${sessionScope.csrf}">
</head>
<body>
<a class="saltar" href="#contenido">Saltar al contenido</a>
<c:if test="${not empty sessionScope.usuario}">
    <header class="cabecera">
        <div class="cabecera-fila">
            <a class="marca" href="${ctx}/dashboard" aria-label="EurekaBank, ir al panel">
                <svg viewBox="0 0 40 40" aria-hidden="true"><rect width="40" height="40" rx="10" fill="#f0b429"/><path d="M12 11h16v4H17v4h9v4h-9v4h11v4H12z" fill="#0e2a47"/></svg>
                EurekaBank
            </a>
            <nav class="menu" aria-label="Principal">
                <a href="${ctx}/dashboard" <c:if test="${seccion == 'dashboard'}">aria-current="page"</c:if>>Panel</a>
                <a href="${ctx}/cuentas" <c:if test="${seccion == 'cuentas'}">aria-current="page"</c:if>>Cuentas</a>
                <a href="${ctx}/movimientos" <c:if test="${seccion == 'movimientos'}">aria-current="page"</c:if>>Movimientos</a>
                <a href="${ctx}/operaciones" <c:if test="${seccion == 'operaciones'}">aria-current="page"</c:if>>Operaciones</a>
                <a href="${ctx}/conversion" <c:if test="${seccion == 'conversion'}">aria-current="page"</c:if>>Conversión</a>
                <a href="${ctx}/pagos/qr" <c:if test="${seccion == 'pagos'}">aria-current="page"</c:if>>Pagar con QR</a>
                <a href="${ctx}/agencias" <c:if test="${seccion == 'agencias'}">aria-current="page"</c:if>>Agencias</a>
                <c:if test="${sessionScope.usuario.admin}">
                    <a href="${ctx}/admin" <c:if test="${seccion == 'admin'}">aria-current="page"</c:if>>Administración</a>
                </c:if>
            </nav>
            <div class="usuario">
                <div class="quien"><b><c:out value="${sessionScope.usuario.nombreCompleto}"/></b><c:out value="${sessionScope.usuario.username}"/></div>
                <span class="avatar" aria-hidden="true"><c:out value="${eb:iniciales(sessionScope.usuario.nombreCompleto)}"/></span>
                <form method="post" action="${ctx}/logout">
                    <input type="hidden" name="_csrf" value="${sessionScope.csrf}">
                    <button class="boton claro pequeno" type="submit">Salir</button>
                </form>
            </div>
        </div>
    </header>
</c:if>

<main id="contenido" class="${empty sessionScope.usuario ? '' : 'pagina'}">
    <c:if test="${not empty aviso}">
        <div class="aviso ${aviso.tipo}" role="${aviso.tipo == 'error' ? 'alert' : 'status'}"><span><c:out value="${aviso.texto}"/></span></div>
    </c:if>
    <jsp:doBody/>
</main>
<c:if test="${not empty sessionScope.usuario}">
    <footer class="pie-pagina">EurekaBank · Prototipo académico: no procesa dinero real ni se conecta a la banca.</footer>
</c:if>
<script src="${ctx}/js/app.js"></script>
<jsp:invoke fragment="extra"/>
</body>
</html>

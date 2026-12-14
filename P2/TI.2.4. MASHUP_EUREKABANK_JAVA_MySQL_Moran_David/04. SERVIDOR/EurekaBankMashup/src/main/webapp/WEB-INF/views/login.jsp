<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <meta name="theme-color" content="#0e2a47">
    <title>Ingresar · EurekaBank</title>
    <link rel="icon" href="${ctx}/img/favicon.svg" type="image/svg+xml">
    <link rel="stylesheet" href="${ctx}/css/eurekabank.css">
</head>
<body>
<main class="login-page" id="contenido">
    <div class="login-background" aria-hidden="true">
        <div class="login-slide"></div><div class="login-slide"></div><div class="login-slide"></div><div class="login-slide"></div>
    </div>

    <section class="login-panel">
        <img class="login-banner" src="${ctx}/img/login/banner.jpg" alt="">
        <div class="login-marca">
            <svg viewBox="0 0 40 40" aria-hidden="true"><rect width="40" height="40" rx="10" fill="#0e2a47"/><path d="M12 11h16v4H17v4h9v4h-9v4h11v4H12z" fill="#f0b429"/></svg>
            <span>EurekaBank</span>
        </div>

        <div class="login-form">
            <h1>Bienvenido a su banca en línea</h1>
            <p class="sub">Ingrese su usuario y contraseña para continuar.</p>

            <c:if test="${not empty aviso}">
                <div class="aviso ${aviso.tipo}" role="${aviso.tipo == 'error' ? 'alert' : 'status'}"><span><c:out value="${aviso.texto}"/></span></div>
            </c:if>

            <form method="post" action="${ctx}/login" autocomplete="on">
                <input type="hidden" name="_csrf" value="${sessionScope.csrf}">
                <input type="hidden" name="destino" value="<c:out value='${destino}'/>">
                <label for="username" class="solo-lectores">Usuario</label>
                <div class="login-input">
                    <span class="login-icono" aria-hidden="true"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="8" r="4"/><path d="M4 21c0-4.4 3.6-7 8-7s8 2.6 8 7"/></svg></span>
                    <input id="username" name="username" type="text" placeholder="Usuario" value="<c:out value='${usuarioIngresado}'/>" autocomplete="username" autocapitalize="none" spellcheck="false" maxlength="50" required autofocus>
                </div>
                <label for="password" class="solo-lectores">Contraseña</label>
                <div class="login-input">
                    <span class="login-icono" aria-hidden="true"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="5" y="11" width="14" height="9" rx="2"/><path d="M8 11V8a4 4 0 0 1 8 0v3"/></svg></span>
                    <input id="password" name="password" type="password" placeholder="Contraseña" autocomplete="current-password" maxlength="72" required>
                </div>
                <button class="login-btn" type="submit">Iniciar sesión</button>
            </form>
            <p class="login-pie">¿Aún no tiene cuenta? <a href="${ctx}/registro">Regístrese aquí</a></p>
            <p class="login-pie" style="margin-top:6px">Prototipo académico · Arquitectura de Software · ESPE · GR07</p>
        </div>
    </section>
</main>
<script src="${ctx}/js/app.js"></script>
</body>
</html>

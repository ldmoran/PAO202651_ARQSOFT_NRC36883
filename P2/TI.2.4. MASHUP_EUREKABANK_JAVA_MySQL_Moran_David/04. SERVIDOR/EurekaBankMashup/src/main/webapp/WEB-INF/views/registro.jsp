<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <meta name="theme-color" content="#0e2a47">
    <title>Crear cuenta · EurekaBank</title>
    <link rel="icon" href="${ctx}/img/favicon.svg" type="image/svg+xml">
    <link rel="stylesheet" href="${ctx}/css/eurekabank.css">
</head>
<body>
<main class="login-page" id="contenido">
    <div class="login-background" aria-hidden="true">
        <div class="login-slide"></div><div class="login-slide"></div><div class="login-slide"></div><div class="login-slide"></div>
    </div>

    <section class="login-panel registro">
        <img class="login-banner" src="${ctx}/img/login/banner.jpg" alt="">
        <div class="login-marca">
            <svg viewBox="0 0 40 40" aria-hidden="true"><rect width="40" height="40" rx="10" fill="#0e2a47"/><path d="M12 11h16v4H17v4h9v4h-9v4h11v4H12z" fill="#f0b429"/></svg>
            <span>EurekaBank</span>
        </div>

        <div class="login-form">
            <h1>Cree su cuenta</h1>
            <p class="sub">Se abre una cuenta de ahorros en USD con saldo cero. Después podrá depositar y operar.</p>

            <c:if test="${not empty aviso}">
                <div class="aviso ${aviso.tipo}" role="alert"><span><c:out value="${aviso.texto}"/></span></div>
            </c:if>

            <form method="post" action="${ctx}/registro" autocomplete="off">
                <input type="hidden" name="_csrf" value="${sessionScope.csrf}">
                <div class="login-fila">
                    <div class="login-input"><input name="nombre" type="text" placeholder="Nombres" maxlength="80" value="<c:out value='${f.nombre}'/>" aria-label="Nombres" required autofocus></div>
                    <div class="login-input"><input name="apellido" type="text" placeholder="Apellidos" maxlength="80" value="<c:out value='${f.apellido}'/>" aria-label="Apellidos" required></div>
                </div>
                <div class="login-fila">
                    <div class="login-input"><input name="identificacion" type="text" inputmode="numeric" placeholder="Cédula" maxlength="20" value="<c:out value='${f.identificacion}'/>" aria-label="Cédula" required></div>
                    <div class="login-input"><input name="telefono" type="tel" placeholder="Teléfono (opcional)" maxlength="20" value="<c:out value='${f.telefono}'/>" aria-label="Teléfono"></div>
                </div>
                <div class="login-input"><input name="correo" type="email" placeholder="Correo electrónico" maxlength="120" value="<c:out value='${f.correo}'/>" aria-label="Correo electrónico" required></div>
                <div class="login-input"><input name="username" type="text" placeholder="Usuario (3 a 50 caracteres)" maxlength="50" autocapitalize="none" spellcheck="false" value="<c:out value='${f.username}'/>" aria-label="Usuario" required></div>
                <div class="login-fila">
                    <div class="login-input"><input name="clave" type="password" placeholder="Contraseña" minlength="10" maxlength="72" autocomplete="new-password" aria-label="Contraseña" required></div>
                    <div class="login-input"><input name="clave2" type="password" placeholder="Repetir contraseña" minlength="10" maxlength="72" autocomplete="new-password" aria-label="Repetir contraseña" required></div>
                </div>
                <p class="login-pie" style="margin:0 0 4px;text-align:left">Mínimo 10 caracteres, con letras y números.</p>
                <button class="login-btn" type="submit">Crear mi cuenta</button>
            </form>
            <p class="login-pie">¿Ya tiene cuenta? <a href="${ctx}/login">Iniciar sesión</a></p>
        </div>
    </section>
</main>
<script src="${ctx}/js/app.js"></script>
</body>
</html>

<%@ page contentType="text/html;charset=UTF-8" isErrorPage="true" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<t:layout titulo="${empty errorTitulo ? 'Algo salió mal' : errorTitulo}" seccion="">
    <section class="tarjeta" style="max-width:560px;margin:40px auto;text-align:center">
        <c:if test="${not empty errorCodigo}"><p class="suave">Error <c:out value="${errorCodigo}"/></p></c:if>
        <h1><c:out value="${empty errorTitulo ? 'Algo salió mal' : errorTitulo}"/></h1>
        <p><c:out value="${empty errorMensaje ? 'No pudimos completar la solicitud. Intente de nuevo en unos minutos.' : errorMensaje}"/></p>
        <p style="margin-top:20px"><a class="boton" href="${ctx}/dashboard">Volver al inicio</a></p>
    </section>
</t:layout>

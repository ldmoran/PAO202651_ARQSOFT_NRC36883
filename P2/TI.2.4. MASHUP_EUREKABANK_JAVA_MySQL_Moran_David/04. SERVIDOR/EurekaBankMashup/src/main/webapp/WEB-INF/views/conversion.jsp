<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="eb" uri="https://eurekabank.example/tags" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<t:layout titulo="${titulo}" seccion="${seccion}">
    <div class="pagina-cabecera"><div><h1>Conversión de monedas</h1><p>Consulte cuánto equivale un importe en otra moneda. Es solo informativo: no cambia ningún saldo.</p></div></div>
    <div class="rejilla cols-2" style="align-items:start">
        <section class="tarjeta" aria-labelledby="t-conv">
            <h2 id="t-conv">Convertir</h2>
            <form class="formulario" method="get" action="${ctx}/conversion">
                <div class="campo">
                    <label for="importe">Importe</label>
                    <input id="importe" name="importe" type="text" inputmode="decimal" placeholder="100.00" value="<c:out value='${importe}'/>" required autocomplete="off">
                </div>
                <div class="par">
                    <div class="campo">
                        <label for="origen">De</label>
                        <select id="origen" name="origen">
                            <c:forEach items="${monedas}" var="m"><option value="${m.key}" <c:if test="${m.key == origen}">selected</c:if>><c:out value="${m.key}"/> — <c:out value="${m.value}"/></option></c:forEach>
                        </select>
                    </div>
                    <div class="campo">
                        <label for="destino">A</label>
                        <select id="destino" name="destino">
                            <c:forEach items="${monedas}" var="m"><option value="${m.key}" <c:if test="${m.key == destino}">selected</c:if>><c:out value="${m.key}"/> — <c:out value="${m.value}"/></option></c:forEach>
                        </select>
                    </div>
                </div>
                <div><button class="boton" type="submit">Convertir</button></div>
            </form>
            <c:if test="${not empty resultado}">
                <div class="resultado" aria-live="polite">
                    <span class="suave"><c:out value="${eb:dinero(resultado.importe, resultado.origen)}"/> equivalen a</span>
                    <strong><c:out value="${eb:dinero(resultado.resultado, resultado.destino)}"/></strong>
                    <span class="pequeno">Tasa 1 <c:out value="${resultado.tasa.origen}"/> = <c:out value="${eb:tasa(resultado.tasa.tasa)} ${resultado.tasa.destino}"/> · cotización del <c:out value="${eb:fecha(resultado.tasa.fecha)}"/><c:if test="${resultado.tasa.obsoleta}"> · última conocida: el servicio no respondió</c:if></span>
                </div>
            </c:if>
            <p class="suave pequeno" style="margin-top:14px">Tasas de referencia de <c:out value="${fuente}"/>; no son cotizaciones en tiempo real y no se usan para mover dinero.</p>
        </section>

        <section class="tarjeta" aria-labelledby="t-mis">
            <h2 id="t-mis">Sus cuentas</h2>
            <c:choose>
                <c:when test="${empty cuentas}"><p class="vacio">No tiene cuentas todavía.</p></c:when>
                <c:otherwise>
                    <div class="tabla-caja"><table class="tabla">
                        <thead><tr><th>Cuenta</th><th class="der">Saldo</th><th></th></tr></thead>
                        <tbody>
                        <c:forEach items="${cuentas}" var="c">
                            <tr>
                                <td><c:out value="${c.numero}"/><div class="suave pequeno"><c:out value="${c.tipo}"/></div></td>
                                <td class="der"><c:out value="${eb:dinero(c.saldo, c.moneda)}"/></td>
                                <td class="der"><a class="pequeno" href="${ctx}/conversion?importe=${c.saldo}&amp;origen=${c.moneda}&amp;destino=${destino}">Convertir saldo</a></td>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table></div>
                </c:otherwise>
            </c:choose>
        </section>
    </div>
</t:layout>

<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="eb" uri="https://eurekabank.example/tags" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<t:layout titulo="${titulo}" seccion="${seccion}">
    <div class="pagina-cabecera">
        <div>
            <h1>Hola, <c:out value="${sessionScope.usuario.nombreCompleto}"/></h1>
            <p>Estas son sus cuentas y lo que equivalen en otra moneda.</p>
        </div>
        <form class="filtro-moneda" method="get" action="${ctx}/dashboard">
            <label for="moneda"><b>Ver equivalente en</b></label>
            <select id="moneda" name="moneda" data-autoenviar>
                <c:forEach items="${monedas}" var="m">
                    <option value="${m.key}" <c:if test="${m.key == monedaEq}">selected</c:if>><c:out value="${m.key}"/> — <c:out value="${m.value}"/></option>
                </c:forEach>
            </select>
            <noscript><button class="boton secundario pequeno" type="submit">Ver</button></noscript>
        </form>
    </div>

    <c:choose>
        <c:when test="${empty cuentas}">
            <div class="tarjeta vacio"><h2>Aún no tiene cuentas</h2><p>Acérquese a una <a href="${ctx}/agencias">agencia</a> para abrir una.</p></div>
        </c:when>
        <c:otherwise>
            <div class="rejilla cols-auto">
                <c:forEach items="${cuentas}" var="ce">
                    <article class="cuenta ${ce.cuenta.activa ? '' : 'inactiva'}" aria-label="Cuenta ${ce.cuenta.numero}">
                        <span class="tipo"><c:out value="${ce.cuenta.tipo}"/> · <c:out value="${ce.cuenta.estado}"/></span>
                        <span class="numero"><c:out value="${ce.cuenta.numero}"/></span>
                        <span class="saldo"><c:out value="${eb:dinero(ce.cuenta.saldo, ce.cuenta.moneda)}"/></span>
                        <div class="equivalente">
                            <c:choose>
                                <c:when test="${ce.cuenta.moneda == ce.monedaEquivalente}">Ya está en <b><c:out value="${ce.monedaEquivalente}"/></b>.</c:when>
                                <c:when test="${not empty ce.equivalente}">
                                    Equivale a <b><c:out value="${eb:dinero(ce.equivalente, ce.monedaEquivalente)}"/></b>
                                    <div class="pequeno">Tasa 1 <c:out value="${ce.tasa.origen}"/> = <c:out value="${eb:tasa(ce.tasa.tasa)} ${ce.tasa.destino}"/> · cotización del <c:out value="${eb:fecha(ce.tasa.fecha)}"/><c:if test="${ce.tasa.obsoleta}"> (última conocida: el servicio no respondió)</c:if></div>
                                </c:when>
                                <c:otherwise><span class="pequeno">No se pudo consultar la tasa de cambio: <c:out value="${ce.aviso}"/></span></c:otherwise>
                            </c:choose>
                        </div>
                        <div class="pie">
                            <a href="${ctx}/movimientos?cuenta=${ce.cuenta.id}">Movimientos</a>
                            <c:if test="${ce.cuenta.activa}">
                                <a href="${ctx}/operaciones?pestana=deposito&amp;cuenta=${ce.cuenta.id}">Depositar</a>
                                <a href="${ctx}/operaciones?pestana=transferencia&amp;cuenta=${ce.cuenta.id}">Transferir</a>
                            </c:if>
                        </div>
                    </article>
                </c:forEach>
            </div>
            <p class="suave pequeno" style="margin-top:12px">La conversión es informativa (tasas de referencia de <c:out value="${fuente}"/>, no cotizaciones en tiempo real) y nunca modifica sus saldos.</p>
        </c:otherwise>
    </c:choose>

    <section class="tarjeta" style="margin-top:22px" aria-labelledby="t-recientes">
        <div class="tarjeta-cabecera"><h2 id="t-recientes" style="margin:0">Últimos movimientos</h2><a class="boton secundario pequeno" href="${ctx}/movimientos">Ver todos</a></div>
        <c:choose>
            <c:when test="${empty recientes}"><p class="vacio">Todavía no hay movimientos.</p></c:when>
            <c:otherwise>
                <div class="tabla-caja"><table class="tabla">
                    <thead><tr><th>Fecha</th><th>Movimiento</th><th class="ocultar-movil">Cuenta</th><th class="der">Valor</th><th class="der ocultar-movil">Saldo</th></tr></thead>
                    <tbody>
                    <c:forEach items="${recientes}" var="m">
                        <tr>
                            <td><c:out value="${eb:fechaHora(m.fecha)}"/></td>
                            <td><c:out value="${m.etiqueta}"/><div class="suave pequeno"><c:out value="${m.descripcion}"/></div></td>
                            <td class="ocultar-movil"><c:out value="${m.cuenta}"/></td>
                            <td class="der ${m.credito ? 'credito' : 'debito'}"><c:out value="${m.credito ? '+' : '−'} ${eb:numero(m.valor)}"/></td>
                            <td class="der ocultar-movil"><c:out value="${eb:numero(m.saldoResultante)}"/></td>
                        </tr>
                    </c:forEach>
                    </tbody>
                </table></div>
            </c:otherwise>
        </c:choose>
    </section>
</t:layout>

<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="eb" uri="https://eurekabank.example/tags" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<t:layout titulo="${titulo}" seccion="${seccion}">
    <div class="pagina-cabecera"><div><h1>Movimientos</h1><p>Historial de depósitos, retiros, transferencias y pagos QR de una de sus cuentas.</p></div></div>

    <c:choose>
        <c:when test="${empty cuentas}"><div class="tarjeta vacio">No tiene cuentas todavía.</div></c:when>
        <c:otherwise>
            <form class="tarjeta formulario" method="get" action="${ctx}/movimientos" style="margin-bottom:18px">
                <div class="par">
                    <div class="campo">
                        <label for="cuenta">Cuenta</label>
                        <select id="cuenta" name="cuenta" data-autoenviar>
                            <c:forEach items="${cuentas}" var="c">
                                <option value="${c.id}" <c:if test="${c.id == cuentaActual.id}">selected</c:if>><c:out value="${c.numero}"/> · <c:out value="${c.tipo}"/> · <c:out value="${eb:dinero(c.saldo, c.moneda)}"/></option>
                            </c:forEach>
                        </select>
                    </div>
                    <div class="campo">
                        <label for="tipo">Tipo de movimiento</label>
                        <select id="tipo" name="tipo" data-autoenviar>
                            <option value="">Todos</option>
                            <c:forEach items="${tipos}" var="t">
                                <option value="${t.name()}" <c:if test="${t.name() == tipoActual}">selected</c:if>><c:out value="${t.etiqueta}"/></option>
                            </c:forEach>
                        </select>
                    </div>
                </div>
                <noscript><button class="boton" type="submit">Filtrar</button></noscript>
            </form>

            <c:if test="${not empty pagina}">
                <section class="tarjeta" aria-label="Lista de movimientos">
                    <div class="tarjeta-cabecera">
                        <h2 style="margin:0">Cuenta <c:out value="${cuentaActual.numero}"/></h2>
                        <span class="suave">Saldo actual: <b class="num"><c:out value="${eb:dinero(cuentaActual.saldo, cuentaActual.moneda)}"/></b></span>
                    </div>
                    <c:choose>
                        <c:when test="${empty pagina.items}"><p class="vacio">No hay movimientos con ese filtro.</p></c:when>
                        <c:otherwise>
                            <div class="tabla-caja"><table class="tabla">
                                <thead><tr><th>Fecha</th><th>Movimiento</th><th class="der">Valor</th><th class="der">Saldo resultante</th></tr></thead>
                                <tbody>
                                <c:forEach items="${pagina.items}" var="m">
                                    <tr>
                                        <td><c:out value="${eb:fechaHora(m.fecha)}"/></td>
                                        <td><c:out value="${m.etiqueta}"/><div class="suave pequeno"><c:out value="${m.descripcion}"/></div></td>
                                        <td class="der ${m.credito ? 'credito' : 'debito'}"><c:out value="${m.credito ? '+' : '−'} ${eb:numero(m.valor)}"/></td>
                                        <td class="der"><c:out value="${eb:numero(m.saldoResultante)}"/></td>
                                    </tr>
                                </c:forEach>
                                </tbody>
                            </table></div>
                            <nav class="paginacion" aria-label="Paginación">
                                <span class="suave pequeno">Página <c:out value="${pagina.pagina}"/> de <c:out value="${pagina.totalPaginas}"/> · <c:out value="${pagina.total}"/> movimientos</span>
                                <span style="display:flex;gap:8px">
                                    <c:if test="${pagina.hayAnterior}"><a class="boton secundario pequeno" href="${ctx}/movimientos?cuenta=${cuentaActual.id}&amp;tipo=${tipoActual}&amp;pagina=${pagina.pagina - 1}">Anterior</a></c:if>
                                    <c:if test="${pagina.haySiguiente}"><a class="boton secundario pequeno" href="${ctx}/movimientos?cuenta=${cuentaActual.id}&amp;tipo=${tipoActual}&amp;pagina=${pagina.pagina + 1}">Siguiente</a></c:if>
                                </span>
                            </nav>
                        </c:otherwise>
                    </c:choose>
                </section>
            </c:if>
        </c:otherwise>
    </c:choose>
</t:layout>

<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="eb" uri="https://eurekabank.example/tags" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<t:layout titulo="${titulo}" seccion="${seccion}">
    <div class="pagina-cabecera"><div><h1>Operaciones</h1><p>Deposite, retire o transfiera. Revise los datos antes de enviar: las operaciones no se pueden deshacer desde aquí.</p></div></div>

    <c:choose>
        <c:when test="${empty cuentas}"><div class="tarjeta vacio">No tiene cuentas para operar.</div></c:when>
        <c:otherwise>
            <div class="tarjeta">
                <div class="pestanas" role="tablist">
                    <a href="${ctx}/operaciones?pestana=deposito&amp;cuenta=${cuentaSel}" role="tab" <c:if test="${pestana == 'deposito'}">aria-current="page"</c:if>>Depósito</a>
                    <a href="${ctx}/operaciones?pestana=retiro&amp;cuenta=${cuentaSel}" role="tab" <c:if test="${pestana == 'retiro'}">aria-current="page"</c:if>>Retiro</a>
                    <a href="${ctx}/operaciones?pestana=transferencia&amp;cuenta=${cuentaSel}" role="tab" <c:if test="${pestana == 'transferencia'}">aria-current="page"</c:if>>Transferencia</a>
                </div>

                <c:set var="accion" value="${pestana == 'retiro' ? '/operaciones/retirar' : (pestana == 'transferencia' ? '/operaciones/transferir' : '/operaciones/depositar')}"/>
                <form class="formulario" method="post" action="${ctx}${accion}" data-una-vez>
                    <input type="hidden" name="_csrf" value="${sessionScope.csrf}">
                    <div class="campo">
                        <label for="cuenta"><c:out value="${pestana == 'deposito' ? 'Cuenta que recibe' : 'Cuenta de origen'}"/></label>
                        <select id="cuenta" name="cuenta" required>
                            <c:forEach items="${cuentas}" var="c">
                                <c:if test="${c.activa}">
                                    <option value="${c.id}" <c:if test="${String.valueOf(c.id) == cuentaSel}">selected</c:if>><c:out value="${c.numero}"/> · <c:out value="${c.tipo}"/> · saldo <c:out value="${eb:dinero(c.saldo, c.moneda)}"/></option>
                                </c:if>
                            </c:forEach>
                        </select>
                    </div>

                    <c:if test="${pestana == 'transferencia'}">
                        <div class="campo">
                            <label for="destino">Número de cuenta destino</label>
                            <input id="destino" name="destino" type="text" inputmode="numeric" pattern="[0-9]{6,20}" maxlength="20" value="<c:out value='${valorDestino}'/>" required data-titular="${ctx}/api/titular" autocomplete="off">
                            <span class="ayuda" id="titular-destino" aria-live="polite">Escriba el número y verá el titular antes de enviar.</span>
                        </div>
                    </c:if>

                    <div class="par">
                        <div class="campo">
                            <label for="importe">Importe</label>
                            <input id="importe" name="importe" type="text" inputmode="decimal" placeholder="0.00" value="<c:out value='${valorImporte}'/>" required autocomplete="off">
                            <span class="ayuda">Mayor que cero, hasta dos decimales.</span>
                        </div>
                        <div class="campo">
                            <label for="descripcion">Descripción (opcional)</label>
                            <input id="descripcion" name="descripcion" type="text" maxlength="120" value="<c:out value='${valorDescripcion}'/>">
                        </div>
                    </div>
                    <div><button class="boton" type="submit" data-confirmar="${pestana == 'transferencia' ? 'Se enviará el dinero a la cuenta indicada. ¿Confirmar la transferencia?' : (pestana == 'retiro' ? '¿Confirmar el retiro?' : '')}">
                        <c:out value="${pestana == 'retiro' ? 'Retirar' : (pestana == 'transferencia' ? 'Transferir' : 'Depositar')}"/>
                    </button></div>
                </form>
            </div>
        </c:otherwise>
    </c:choose>
</t:layout>

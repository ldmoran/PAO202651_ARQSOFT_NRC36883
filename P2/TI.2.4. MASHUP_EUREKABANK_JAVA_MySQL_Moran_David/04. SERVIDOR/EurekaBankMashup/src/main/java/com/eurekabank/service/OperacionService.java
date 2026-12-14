package com.eurekabank.service;

import com.eurekabank.config.JpaUtil;
import com.eurekabank.dto.Vistas.MovimientoVista;
import com.eurekabank.dto.Vistas.SesionUsuario;
import com.eurekabank.model.Cuenta;
import com.eurekabank.model.Enums.TipoMovimiento;
import com.eurekabank.model.Movimiento;
import com.eurekabank.repository.Repositorios.Auditorias;
import com.eurekabank.repository.Repositorios.Cuentas;
import com.eurekabank.repository.Repositorios.Movimientos;
import com.eurekabank.util.Validacion;
import jakarta.persistence.EntityManager;

import java.math.BigDecimal;

/**
 * Operaciones bancarias (RF06, RF07 y transferencias). Cada operacion es UNA transaccion ACID:
 *  - las cuentas se bloquean (SELECT ... FOR UPDATE) antes de leer el saldo, asi dos operaciones simultaneas
 *    nunca pisan el saldo; en una transferencia se bloquean siempre en orden de id para evitar interbloqueos;
 *  - el importe se valida en el servidor (positivo, 2 decimales, bajo el limite);
 *  - el saldo nunca queda negativo y cada cambio deja su movimiento con el saldo resultante y su auditoria.
 */
public class OperacionService {

    /** Mayor saldo que cabe en DECIMAL(15,2). */
    private static final BigDecimal SALDO_MAXIMO = new BigDecimal("9999999999999.99");

    public MovimientoVista depositar(SesionUsuario sesion, Long idCuenta, BigDecimal importe, String descripcion, String ip) {
        BigDecimal valor = Validacion.validarImporte(importe);
        String texto = descripcionOpcional(descripcion, "Depósito en cuenta");
        return JpaUtil.transaccion(em -> {
            Cuenta cuenta = propiaBloqueada(em, sesion.idCliente(), idCuenta);
            exigirActiva(cuenta, "La cuenta no está activa: no se pueden registrar depósitos.");
            acreditar(cuenta, valor);
            Movimiento m = asentar(em, cuenta, TipoMovimiento.DEPOSITO, valor, texto, null);
            auditar(em, sesion, "DEPOSITO", cuenta.getNumeroCuenta() + " +" + valor, ip);
            return Mapeo.movimiento(m);
        });
    }

    public MovimientoVista retirar(SesionUsuario sesion, Long idCuenta, BigDecimal importe, String descripcion, String ip) {
        BigDecimal valor = Validacion.validarImporte(importe);
        String texto = descripcionOpcional(descripcion, "Retiro de cuenta");
        return JpaUtil.transaccion(em -> {
            Cuenta cuenta = propiaBloqueada(em, sesion.idCliente(), idCuenta);
            exigirActiva(cuenta, "La cuenta no está activa: no se pueden registrar retiros.");
            debitar(cuenta, valor);
            Movimiento m = asentar(em, cuenta, TipoMovimiento.RETIRO, valor, texto, null);
            auditar(em, sesion, "RETIRO", cuenta.getNumeroCuenta() + " -" + valor, ip);
            return Mapeo.movimiento(m);
        });
    }

    /** Transfiere entre cuentas de EurekaBank (la de destino puede ser de otro cliente). Devuelve el movimiento de salida. */
    public MovimientoVista transferir(SesionUsuario sesion, Long idOrigen, String numeroDestino, BigDecimal importe,
                                      String descripcion, String ip) {
        BigDecimal valor = Validacion.validarImporte(importe);
        String numero = Validacion.numeroCuenta(numeroDestino);
        String texto = descripcionOpcional(descripcion, null);
        return JpaUtil.transaccion(em -> {
            Cuentas cuentas = new Cuentas(em);
            Long titularOrigen = cuentas.idClienteDe(idOrigen).orElseThrow(() -> new NegocioException("CUENTA", CuentaService.NO_ES_SUYA));
            if (!titularOrigen.equals(sesion.idCliente())) {
                throw new NegocioException("CUENTA", CuentaService.NO_ES_SUYA);
            }
            Cuenta destinoPrevio = cuentas.porNumero(numero)
                    .orElseThrow(() -> new NegocioException("DESTINO", "La cuenta de destino no existe."));
            if (destinoPrevio.getId().equals(idOrigen)) {
                throw new NegocioException("DESTINO", "La cuenta de destino debe ser distinta de la de origen.");
            }
            // Bloqueo en orden de id: dos transferencias cruzadas no se interbloquean.
            Cuenta primera = cuentas.porIdBloqueando(Math.min(idOrigen, destinoPrevio.getId()))
                    .orElseThrow(() -> new NegocioException("CUENTA", CuentaService.NO_ES_SUYA));
            Cuenta segunda = cuentas.porIdBloqueando(Math.max(idOrigen, destinoPrevio.getId()))
                    .orElseThrow(() -> new NegocioException("CUENTA", CuentaService.NO_ES_SUYA));
            Cuenta origen = primera.getId().equals(idOrigen) ? primera : segunda;
            Cuenta destino = origen == primera ? segunda : primera;

            if (!origen.getCliente().getId().equals(sesion.idCliente())) {
                throw new NegocioException("CUENTA", CuentaService.NO_ES_SUYA);
            }
            exigirActiva(origen, "Su cuenta de origen no está activa.");
            exigirActiva(destino, "La cuenta de destino no está activa.");
            if (!origen.getMoneda().equals(destino.getMoneda())) {
                throw new NegocioException("MONEDA", "Las cuentas tienen monedas distintas (" + origen.getMoneda() + " y "
                        + destino.getMoneda() + "). Solo se transfiere entre cuentas de la misma moneda.");
            }
            debitar(origen, valor);
            acreditar(destino, valor);
            String detalleSalida = texto != null ? texto : "Transferencia a cuenta " + enmascarar(destino.getNumeroCuenta());
            String detalleEntrada = texto != null ? texto : "Transferencia de cuenta " + enmascarar(origen.getNumeroCuenta());
            Movimiento salida = asentar(em, origen, TipoMovimiento.TRANSFERENCIA_SALIDA, valor, detalleSalida, null);
            asentar(em, destino, TipoMovimiento.TRANSFERENCIA_ENTRADA, valor, detalleEntrada, null);
            auditar(em, sesion, "TRANSFERENCIA", origen.getNumeroCuenta() + " -> " + destino.getNumeroCuenta() + " " + valor, ip);
            return Mapeo.movimiento(salida);
        });
    }

    /** Nombre corto del titular de una cuenta, para que el cliente confirme que transfiere a quien quiere. */
    public String titularResumido(String numeroCuenta) {
        String numero = Validacion.numeroCuenta(numeroCuenta);
        return JpaUtil.lectura(em -> {
            Cuenta c = new Cuentas(em).porNumero(numero)
                    .orElseThrow(() -> new NegocioException("DESTINO", "La cuenta de destino no existe."));
            String apellido = c.getCliente().getApellido();
            return c.getCliente().getNombre() + (apellido.isEmpty() ? "" : " " + apellido.charAt(0) + ".") + " (" + c.getMoneda() + ")";
        });
    }

    // ----------------------------------------------------------------------------------------- ayudas internas
    static Cuenta propiaBloqueada(EntityManager em, Long idCliente, Long idCuenta) {
        Cuentas cuentas = new Cuentas(em);
        // primero se comprueba la propiedad (sin bloquear): nadie puede bloquear cuentas ajenas probando ids
        Long titular = cuentas.idClienteDe(idCuenta).orElseThrow(() -> new NegocioException("CUENTA", CuentaService.NO_ES_SUYA));
        if (!titular.equals(idCliente)) {
            throw new NegocioException("CUENTA", CuentaService.NO_ES_SUYA);
        }
        return cuentas.porIdBloqueando(idCuenta).orElseThrow(() -> new NegocioException("CUENTA", CuentaService.NO_ES_SUYA));
    }

    static void exigirActiva(Cuenta cuenta, String mensaje) {
        if (!cuenta.estaActiva()) {
            throw new NegocioException("CUENTA_INACTIVA", mensaje);
        }
    }

    static void debitar(Cuenta cuenta, BigDecimal valor) {
        if (cuenta.getSaldo().compareTo(valor) < 0) {
            throw new NegocioException("SALDO", "Saldo insuficiente: su saldo disponible es " + cuenta.getMoneda() + " "
                    + cuenta.getSaldo().toPlainString() + ".");
        }
        cuenta.debitar(valor);
    }

    static void acreditar(Cuenta cuenta, BigDecimal valor) {
        if (cuenta.getSaldo().add(valor).compareTo(SALDO_MAXIMO) > 0) {
            throw new NegocioException("SALDO", "La operación supera el saldo máximo permitido en la cuenta.");
        }
        cuenta.acreditar(valor);
    }

    /** Crea el movimiento con el saldo que la cuenta tiene DESPUES de aplicar la operacion. */
    static Movimiento asentar(EntityManager em, Cuenta cuenta, TipoMovimiento tipo, BigDecimal valor, String descripcion, Long idPago) {
        Movimiento m = new Movimiento();
        m.setCuenta(cuenta);
        m.setTipo(tipo);
        m.setValor(valor);
        m.setDescripcion(descripcion);
        m.setSaldoResultante(cuenta.getSaldo());
        m.setIdPago(idPago);
        new Movimientos(em).guardar(m);
        return m;
    }

    static void auditar(EntityManager em, SesionUsuario sesion, String accion, String detalle, String ip) {
        new Auditorias(em).registrar(sesion == null ? "(autoregistro)" : sesion.username(), accion, detalle, ip);
    }

    static String enmascarar(String numero) {
        return numero.length() <= 4 ? numero : "*".repeat(numero.length() - 4) + numero.substring(numero.length() - 4);
    }

    private static String descripcionOpcional(String texto, String porDefecto) {
        String limpio = Validacion.textoOpcional(texto, "Descripción", 100);
        return limpio != null ? limpio : porDefecto;
    }
}

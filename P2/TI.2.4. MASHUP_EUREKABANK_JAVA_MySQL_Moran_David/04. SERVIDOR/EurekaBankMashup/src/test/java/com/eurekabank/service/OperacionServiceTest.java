package com.eurekabank.service;

import com.eurekabank.dto.Vistas.MovimientoVista;
import com.eurekabank.dto.Vistas.SesionUsuario;
import com.eurekabank.model.Cliente;
import com.eurekabank.model.Cuenta;
import com.eurekabank.model.Enums.EstadoCuenta;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Casos de prueba CP01 a CP08 del taller (depositos y retiros) mas transferencias y concurrencia. */
class OperacionServiceTest extends BaseDatos {

    private final OperacionService operaciones = new OperacionService();
    private final CuentaService consultas = new CuentaService();
    private Cliente juan;
    private Cuenta cuentaJuan;
    private SesionUsuario sesionJuan;

    @BeforeEach
    void datos() {
        juan = cliente("1712345678", "Juan");
        cuentaJuan = cuenta(juan, "22000012345", "2500.00");
        sesionJuan = sesion(juan);
    }

    @Test
    void cp01_consultarSaldo() {
        assertEquals(d("2500.00"), consultas.cuentaDe(juan.getId(), cuentaJuan.getId()).saldo());
    }

    @Test
    void cp02_depositar() {
        MovimientoVista m = operaciones.depositar(sesionJuan, cuentaJuan.getId(), d("500"), null, "127.0.0.1");
        assertEquals(d("3000.00"), saldo(cuentaJuan.getId()));
        assertEquals(d("3000.00"), m.saldoResultante());
        assertEquals("DEPOSITO", m.tipo());
    }

    @Test
    void cp03_retirar() {
        MovimientoVista m = operaciones.retirar(sesionJuan, cuentaJuan.getId(), d("300"), null, "127.0.0.1");
        assertEquals(d("2200.00"), saldo(cuentaJuan.getId()));
        assertEquals(d("2200.00"), m.saldoResultante());
    }

    @Test
    void cp04_retirarMasQueElSaldoSeRechaza() {
        NegocioException e = assertThrows(NegocioException.class,
                () -> operaciones.retirar(sesionJuan, cuentaJuan.getId(), d("5000"), null, "127.0.0.1"));
        assertEquals("SALDO", e.getCodigo());
        assertEquals(d("2500.00"), saldo(cuentaJuan.getId()), "el saldo no cambia");
        assertEquals(0, contar("Movimiento"), "no se registra ningun movimiento");
    }

    @Test
    void cp05_depositarNegativoSeRechaza() {
        assertThrows(NegocioException.class, () -> operaciones.depositar(sesionJuan, cuentaJuan.getId(), d("-100"), null, "ip"));
        assertEquals(d("2500.00"), saldo(cuentaJuan.getId()));
    }

    @Test
    void cp06_retirarCeroSeRechaza() {
        assertThrows(NegocioException.class, () -> operaciones.retirar(sesionJuan, cuentaJuan.getId(), d("0"), null, "ip"));
    }

    @Test
    void cp07_operarCuentaInexistenteSeRechaza() {
        assertThrows(NegocioException.class, () -> operaciones.depositar(sesionJuan, 99999L, d("10"), null, "ip"));
    }

    @Test
    void cp08_operarCuentaInactivaSeRechaza() {
        Cuenta inactiva = cuenta(juan, "22000012399", "100.00");
        com.eurekabank.config.JpaUtil.ejecutarEnTransaccion(em -> em.find(Cuenta.class, inactiva.getId()).setEstado(EstadoCuenta.INACTIVA));
        assertThrows(NegocioException.class, () -> operaciones.depositar(sesionJuan, inactiva.getId(), d("10"), null, "ip"));
        assertThrows(NegocioException.class, () -> operaciones.retirar(sesionJuan, inactiva.getId(), d("10"), null, "ip"));
        assertEquals(d("100.00"), saldo(inactiva.getId()));
    }

    @Test
    void noSePuedeOperarUnaCuentaAjena() {
        Cliente ana = cliente("1700000002", "Ana");
        Cuenta cuentaAna = cuenta(ana, "22000099999", "50.00");
        NegocioException e = assertThrows(NegocioException.class,
                () -> operaciones.retirar(sesionJuan, cuentaAna.getId(), d("10"), null, "ip"));
        assertEquals("CUENTA", e.getCodigo());
        assertEquals(d("50.00"), saldo(cuentaAna.getId()));
        assertThrows(NegocioException.class, () -> consultas.cuentaDe(juan.getId(), cuentaAna.getId()));
    }

    @Test
    void importesConMasDeDosDecimalesOEnTextoInvalidoSeRechazan() {
        assertThrows(NegocioException.class, () -> com.eurekabank.util.Validacion.importe("10.555"));
        assertThrows(NegocioException.class, () -> com.eurekabank.util.Validacion.importe("abc"));
        assertThrows(NegocioException.class, () -> com.eurekabank.util.Validacion.importe("-5"));
        assertEquals(d("45.50"), com.eurekabank.util.Validacion.importe("45,50"));
    }

    @Test
    void transferenciaMueveElDineroYDejaDosMovimientos() {
        Cliente ana = cliente("1700000002", "Ana");
        Cuenta cuentaAna = cuenta(ana, "22000099999", "50.00");
        operaciones.transferir(sesionJuan, cuentaJuan.getId(), "22000099999", d("100.25"), null, "ip");
        assertEquals(d("2399.75"), saldo(cuentaJuan.getId()));
        assertEquals(d("150.25"), saldo(cuentaAna.getId()));
        assertEquals(2, contar("Movimiento"));
    }

    @Test
    void transferenciaRechazaMonedasDistintasSaldoCortoYMismaCuenta() {
        Cliente ana = cliente("1700000002", "Ana");
        cuenta(ana, "22000099999", "50.00", "EUR");
        assertEquals("MONEDA", assertThrows(NegocioException.class,
                () -> operaciones.transferir(sesionJuan, cuentaJuan.getId(), "22000099999", d("10"), null, "ip")).getCodigo());
        // a la misma cuenta de origen
        assertEquals("DESTINO", assertThrows(NegocioException.class,
                () -> operaciones.transferir(sesionJuan, cuentaJuan.getId(), "22000012345", d("10"), null, "ip")).getCodigo());
        // a una cuenta que no existe
        assertEquals("DESTINO", assertThrows(NegocioException.class,
                () -> operaciones.transferir(sesionJuan, cuentaJuan.getId(), "22000011111", d("10"), null, "ip")).getCodigo());
        assertEquals(d("2500.00"), saldo(cuentaJuan.getId()));
    }

    /** Dos retiros simultaneos de 1.500 con saldo 2.500: solo uno puede salir; el saldo jamas queda negativo. */
    @Test
    void retirosSimultaneosNoDejanElSaldoNegativo() throws Exception {
        List<Callable<Boolean>> tareas = new ArrayList<>();
        CountDownLatch salida = new CountDownLatch(1);
        for (int i = 0; i < 4; i++) {
            tareas.add(() -> {
                salida.await();
                try {
                    operaciones.retirar(sesionJuan, cuentaJuan.getId(), d("1500"), null, "ip");
                    return true;
                } catch (NegocioException e) {
                    return false;
                }
            });
        }
        ExecutorService pool = Executors.newFixedThreadPool(4);
        List<Future<Boolean>> resultados = new ArrayList<>();
        for (Callable<Boolean> t : tareas) {
            resultados.add(pool.submit(t));
        }
        salida.countDown();
        long exitosos = 0;
        for (Future<Boolean> f : resultados) {
            if (f.get()) {
                exitosos++;
            }
        }
        pool.shutdown();
        assertEquals(1, exitosos, "solo un retiro de 1.500 cabe en 2.500");
        assertEquals(d("1000.00"), saldo(cuentaJuan.getId()));
        assertTrue(saldo(cuentaJuan.getId()).signum() >= 0);
    }

    /** Transferencias cruzadas A->B y B->A al mismo tiempo: no se interbloquean y el total se conserva. */
    @Test
    void transferenciasCruzadasNoSeInterbloqueanYConservanElTotal() throws Exception {
        Cliente ana = cliente("1700000002", "Ana");
        Cuenta cuentaAna = cuenta(ana, "22000099999", "2500.00");
        SesionUsuario sesionAna = sesion(ana);
        ExecutorService pool = Executors.newFixedThreadPool(8);
        List<Future<?>> trabajos = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            trabajos.add(pool.submit(() -> operaciones.transferir(sesionJuan, cuentaJuan.getId(), "22000099999", d("7.50"), null, "ip")));
            trabajos.add(pool.submit(() -> operaciones.transferir(sesionAna, cuentaAna.getId(), "22000012345", d("3.25"), null, "ip")));
        }
        for (Future<?> f : trabajos) {
            f.get();
        }
        pool.shutdown();
        BigDecimal total = saldo(cuentaJuan.getId()).add(saldo(cuentaAna.getId()));
        assertEquals(d("5000.00"), total, "el dinero total no cambia");
        assertEquals(d("2500.00").subtract(d("150.00")).add(d("65.00")), saldo(cuentaJuan.getId()));
    }
}

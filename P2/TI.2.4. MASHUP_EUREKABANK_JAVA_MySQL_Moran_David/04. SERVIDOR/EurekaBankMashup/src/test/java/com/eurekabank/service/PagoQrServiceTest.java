package com.eurekabank.service;

import com.eurekabank.config.JpaUtil;
import com.eurekabank.dto.Vistas.ComercioIdentificado;
import com.eurekabank.dto.Vistas.PagoVista;
import com.eurekabank.dto.Vistas.SesionUsuario;
import com.eurekabank.model.Cliente;
import com.eurekabank.model.CodigoQr;
import com.eurekabank.model.Cuenta;
import com.eurekabank.model.Enums.EstadoRegistro;
import com.eurekabank.model.Enums.Rol;
import com.eurekabank.model.Establecimiento;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Matriz de pruebas QR01 a QR16, reglas RN01 a RN12 y la prueba integral del pago (500 -> 454,50 / 1.000 -> 1.045,50). */
class PagoQrServiceTest extends BaseDatos {

    private static final String TOKEN = "a3f15d8e-9a21-4e72-8d51-3c7f6b2a91d0";
    private static final String QR = "EUREKABANK|PAY|" + TOKEN;

    private final PagoQrService pagos = new PagoQrService();
    private Cliente juan;
    private Cuenta cuentaJuan;
    private SesionUsuario sesionJuan;
    private Cuenta receptora;
    private Establecimiento comercio;

    @BeforeEach
    void datos() {
        juan = cliente("1712345678", "Juan");
        cuentaJuan = cuenta(juan, "22000012345", "500.00");
        sesionJuan = sesion(juan);
        Cliente tienda = cliente("1799999999001", "Supermercado");
        receptora = cuenta(tienda, "99000012345", "1000.00");
        comercio = comercio("Supermercado Los Andes", receptora, TOKEN);
    }

    private String clave() {
        return UUID.randomUUID().toString();
    }

    private PagoVista pagar(String importe) {
        return pagos.procesar(sesionJuan, QR, cuentaJuan.getId(), d(importe), clave(), "ip");
    }

    private String codigo(Runnable r) {
        return assertThrows(NegocioException.class, r::run).getCodigo();
    }

    // ------------------------------------------------------------------------------------------ QR01 a QR04
    @Test
    void qr01_escanearQrValidoIdentificaElComercio() {
        ComercioIdentificado c = pagos.identificar(QR);
        assertEquals("Supermercado Los Andes", c.nombre());
        assertEquals(TOKEN, c.token());
        assertEquals("Supermercado Los Andes", pagos.identificar(TOKEN).nombre(), "tambien acepta el UUID solo");
    }

    @Test
    void qr02_qrInexistenteOFormatoInvalidoSeRechaza() {
        assertEquals("QR_INEXISTENTE", codigo(() -> pagos.identificar("EUREKABANK|PAY|" + UUID.randomUUID())));
        assertEquals("QR", codigo(() -> pagos.identificar("https://phishing.example/pagar")));
        assertEquals("QR", codigo(() -> pagos.identificar("EUREKABANK|PAY|123' OR '1'='1")));
        assertEquals("QR", codigo(() -> pagos.identificar(null)));
    }

    @Test
    void qr03_qrInactivoSeRechaza() {
        JpaUtil.ejecutarEnTransaccion(em -> em.createQuery("update CodigoQr q set q.estado = :e")
                .setParameter("e", EstadoRegistro.INACTIVO).executeUpdate());
        assertEquals("QR_INACTIVO", codigo(() -> pagos.identificar(QR)));
        assertEquals("QR_INACTIVO", codigo(() -> pagar("10")));
    }

    @Test
    void qr04_qrExpiradoSeRechaza() {
        JpaUtil.ejecutarEnTransaccion(em -> em.createQuery("update CodigoQr q set q.fechaExpiracion = :f")
                .setParameter("f", LocalDateTime.now().minusMinutes(1)).executeUpdate());
        assertEquals("QR_INACTIVO", codigo(() -> pagos.identificar(QR)));
    }

    // ------------------------------------------------------------------------------------------ QR05 a QR08
    @Test
    void qr05_importeValidoPermiteContinuar() {
        PagoQrService.Revision r = pagos.revisar(sesionJuan, QR, cuentaJuan.getId(), d("45.50"));
        assertEquals(d("45.50"), r.importe());
        assertEquals(d("454.50"), r.saldoDespues());
        assertEquals(d("500.00"), saldo(cuentaJuan.getId()), "revisar no mueve dinero");
    }

    @Test
    void qr06_importeNegativoOCeroSeRechaza() {
        assertEquals("IMPORTE", codigo(() -> pagar("-5")));
        assertEquals("IMPORTE", codigo(() -> pagar("0")));
        assertEquals(d("500.00"), saldo(cuentaJuan.getId()));
    }

    @Test
    void qr07_cuentaPropiaPermiteValidar() {
        assertEquals(cuentaJuan.getNumeroCuenta(), pagos.revisar(sesionJuan, QR, cuentaJuan.getId(), d("1")).cuenta().numero());
    }

    @Test
    void qr08_cuentaAjenaSeRechaza() {
        Cliente ana = cliente("1700000002", "Ana");
        Cuenta cuentaAna = cuenta(ana, "22000099999", "900.00");
        assertEquals("CUENTA", codigo(() -> pagos.revisar(sesionJuan, QR, cuentaAna.getId(), d("10"))));
        assertEquals("CUENTA", codigo(() -> pagos.procesar(sesionJuan, QR, cuentaAna.getId(), d("10"), clave(), "ip")));
        assertEquals(d("900.00"), saldo(cuentaAna.getId()));
    }

    // ----------------------------------------------------------------------------------------- QR09 a QR12
    @Test
    void qr09_saldoSuficienteProcesaElPago() {
        PagoVista p = pagar("45.50");
        assertEquals("COMPLETADO", p.estado());
        assertTrue(p.referencia().startsWith("EB-"));
    }

    @Test
    void qr10_saldoInsuficienteSeRechaza() {
        assertEquals("SALDO", codigo(() -> pagar("500.01")));
        assertEquals(d("500.00"), saldo(cuentaJuan.getId()));
        assertEquals(d("1000.00"), saldo(receptora.getId()));
        assertEquals(0, contar("Pago"));
    }

    @Test
    void qr11_comercioInactivoSeRechaza() {
        JpaUtil.ejecutarEnTransaccion(em -> em.createQuery("update Establecimiento e set e.estado = :e")
                .setParameter("e", EstadoRegistro.INACTIVO).executeUpdate());
        assertEquals("COMERCIO_INACTIVO", codigo(() -> pagar("10")));
        assertEquals("COMERCIO_INACTIVO", codigo(() -> pagos.identificar(QR)));
    }

    @Test
    void qr12_monedasDiferentesSeRechaza() {
        Cuenta euros = cuenta(juan, "22000012347", "300.00", "EUR");
        assertEquals("MONEDA", codigo(() -> pagos.procesar(sesionJuan, QR, euros.getId(), d("10"), clave(), "ip")));
        assertEquals(d("300.00"), saldo(euros.getId()));
    }

    // ----------------------------------------------------------------------------------------- QR13 y QR14
    @Test
    void qr13_repetirLaSolicitudNoDuplicaElPago() {
        String clave = clave();
        PagoVista a = pagos.procesar(sesionJuan, QR, cuentaJuan.getId(), d("45.50"), clave, "ip");
        PagoVista b = pagos.procesar(sesionJuan, QR, cuentaJuan.getId(), d("45.50"), clave, "ip");
        assertEquals(a.referencia(), b.referencia());
        assertEquals(1, contar("Pago"));
        assertEquals(d("454.50"), saldo(cuentaJuan.getId()), "se cobro una sola vez");
    }

    @Test
    void qr13b_cienClicsSimultaneosConLaMismaClaveCobranUnaSolaVez() throws Exception {
        String clave = clave();
        CountDownLatch salida = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(6);
        List<Future<String>> resultados = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            Callable<String> tarea = () -> {
                salida.await();
                return pagos.procesar(sesionJuan, QR, cuentaJuan.getId(), d("45.50"), clave, "ip").referencia();
            };
            resultados.add(pool.submit(tarea));
        }
        salida.countDown();
        Set<String> referencias = new HashSet<>();
        for (Future<String> f : resultados) {
            referencias.add(f.get());
        }
        pool.shutdown();
        assertEquals(1, referencias.size(), "todas las solicitudes devuelven el mismo pago");
        assertEquals(1, contar("Pago"));
        assertEquals(d("454.50"), saldo(cuentaJuan.getId()));
        assertEquals(d("1045.50"), saldo(receptora.getId()));
    }

    @Test
    void qr13c_unaClaveNoSirveParaOtroCliente() {
        String clave = clave();
        pagos.procesar(sesionJuan, QR, cuentaJuan.getId(), d("10"), clave, "ip");
        Cliente ana = cliente("1700000002", "Ana");
        Cuenta cuentaAna = cuenta(ana, "22000099999", "900.00");
        SesionUsuario sesionAna = sesion(ana);
        assertEquals("CLAVE", codigo(() -> pagos.procesar(sesionAna, QR, cuentaAna.getId(), d("10"), clave, "ip")));
        assertEquals(d("900.00"), saldo(cuentaAna.getId()));
    }

    @Test
    void qr14_siFallaElCreditoSeRevierteTambienElDebito() {
        // El comercio ya esta al maximo permitido: el credito falla DESPUES de calcular el debito del cliente.
        JpaUtil.ejecutarEnTransaccion(em -> em.find(Cuenta.class, receptora.getId()).setSaldo(d("9999999999999.99")));
        assertEquals("SALDO", codigo(() -> pagar("45.50")));
        assertEquals(d("500.00"), saldo(cuentaJuan.getId()), "el cliente no pierde dinero");
        assertEquals(0, contar("Pago"));
        assertEquals(0, contar("Movimiento"));
    }

    // ----------------------------------------------------------------------------------------- QR15 y QR16
    @Test
    void qr15_historialMuestraLosPagosRealizados() {
        pagar("10");
        pagar("20");
        List<PagoVista> historial = pagos.historial(juan.getId());
        assertEquals(2, historial.size());
        assertEquals(d("20.00"), historial.get(0).importe(), "el mas reciente primero");
    }

    @Test
    void qr16_comprobanteAjenoSeDenegaPeroElAdminPuedeVerlo() {
        PagoVista p = pagar("45.50");
        Cliente ana = cliente("1700000002", "Ana");
        SesionUsuario sesionAna = sesion(ana);
        assertEquals("PAGO", codigo(() -> pagos.comprobante(sesionAna, p.referencia())));
        assertEquals(p.referencia(), pagos.comprobante(sesionJuan, p.referencia()).referencia());
        Cliente jefe = cliente("1700000003", "Jefe");
        assertEquals(p.referencia(), pagos.comprobante(sesion(jefe, Rol.ADMIN), p.referencia()).referencia());
    }

    // -------------------------------------------------------------------------------- prueba integral del taller
    @Test
    void pruebaIntegral_saldosYAsientosCuadran() {
        PagoVista p = pagar("45.50");
        assertEquals("Supermercado Los Andes", p.establecimiento());
        assertEquals(d("454.50"), saldo(cuentaJuan.getId()));
        assertEquals(d("1045.50"), saldo(receptora.getId()));
        assertEquals(1, contar("Pago"));
        assertEquals(Long.valueOf(1), JpaUtil.lectura(em -> em.createQuery("select count(m) from Movimiento m where m.tipo = 'PAGO_QR_SALIDA' and m.idPago = :p", Long.class)
                .setParameter("p", p.id()).getSingleResult()));
        assertEquals(Long.valueOf(1), JpaUtil.lectura(em -> em.createQuery("select count(m) from Movimiento m where m.tipo = 'PAGO_QR_ENTRADA' and m.idPago = :p", Long.class)
                .setParameter("p", p.id()).getSingleResult()));
        assertEquals(d("454.50"), JpaUtil.lectura(em -> em.createQuery("select m.saldoResultante from Movimiento m where m.tipo = 'PAGO_QR_SALIDA'", java.math.BigDecimal.class).getSingleResult()));
    }

    // -------------------------------------------------------------------------------------------- anulacion RF21
    @Test
    void anulacion_devuelveElDineroUnaSolaVezYSoloLaHaceUnAdmin() {
        PagoVista p = pagar("45.50");
        assertEquals("PERMISO", codigo(() -> pagos.anular(sesionJuan, p.referencia(), "no me gusta", "ip")));

        Cliente jefe = cliente("1700000003", "Jefe");
        SesionUsuario admin = sesion(jefe, Rol.ADMIN);
        assertEquals("TEXTO", codigo(() -> pagos.anular(admin, p.referencia(), "x", "ip")));
        PagoVista anulado = pagos.anular(admin, p.referencia(), "Compra devuelta por el cliente", "ip");
        assertEquals("ANULADO", anulado.estado());
        assertEquals(d("500.00"), saldo(cuentaJuan.getId()));
        assertEquals(d("1000.00"), saldo(receptora.getId()));
        assertEquals("PAGO", codigo(() -> pagos.anular(admin, p.referencia(), "Segundo intento de anulacion", "ip")));
        assertEquals(d("500.00"), saldo(cuentaJuan.getId()), "no se devolvio dos veces");
    }

    @Test
    void anulacion_noSePermiteSiElComercioNoTieneSaldoParaDevolver() {
        PagoVista p = pagar("45.50");
        JpaUtil.ejecutarEnTransaccion(em -> em.find(Cuenta.class, receptora.getId()).setSaldo(d("10.00")));
        SesionUsuario admin = sesion(cliente("1700000003", "Jefe"), Rol.ADMIN);
        assertEquals("SALDO", codigo(() -> pagos.anular(admin, p.referencia(), "Reverso solicitado por el cliente", "ip")));
        assertEquals("COMPLETADO", pagos.comprobante(admin, p.referencia()).estado());
    }

    @Test
    void noSePuedePagarALaPropiaCuentaDelComercio() {
        Cuenta receptoraPropia = cuenta(juan, "22000077777", "100.00");
        comercio("Mi tienda", receptoraPropia, UUID.randomUUID().toString());
        String qrPropio = JpaUtil.lectura(em -> em.createQuery("select q.token from CodigoQr q where q.establecimiento.cuentaReceptora.id = :c", String.class)
                .setParameter("c", receptoraPropia.getId()).getSingleResult());
        assertEquals("CUENTA", codigo(() -> pagos.procesar(sesionJuan, qrPropio, receptoraPropia.getId(), d("10"), clave(), "ip")));
    }
}

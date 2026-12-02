package ec.edu.monster.eureka;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ec.edu.monster.eureka.controladores.MashupResource;
import ec.edu.monster.eureka.controladores.SolicitudPagoQr;
import ec.edu.monster.eureka.datos.Datos;
import ec.edu.monster.eureka.datos.FuenteDatos;
import ec.edu.monster.eureka.datos.MashupRepositorio;
import ec.edu.monster.eureka.integracion.ProveedorTasas;
import ec.edu.monster.eureka.integracion.QrGenerador;
import ec.edu.monster.eureka.modelos.Mashup.Conversion;
import ec.edu.monster.eureka.modelos.Mashup.Pago;
import ec.edu.monster.eureka.modelos.Mashup.ResultadoPago;
import ec.edu.monster.eureka.modelos.ReglaNegocio;
import ec.edu.monster.eureka.servicios.ServicioMashup;
import jakarta.ws.rs.core.Response;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Pruebas del mashup (conversion, pagos con QR, agencias) contra H2 creada con los scripts reales de "03. BDD". */
class MashupPruebasTest {

    private static final String QR_ANDES = "a3f15d8e-9a21-4e72-8d51-3c7f6b2a91d0"; // Supermercado Los Andes, cuenta 00100005 (soles)
    private static final String QR_MONSTER = "7f3c2b1a-5d4e-4a69-8b21-0c9e8d7f6a55"; // Cafeteria Monster, cuenta 00200003 (dolares)

    /** 1 USD = 3.5 PEN, siempre (sin internet). */
    private static final ProveedorTasas TASAS_FIJAS = (de, a) -> {
        if (de.equals(a)) {
            return new ProveedorTasas.Tasa(de, a, BigDecimal.ONE, null, false);
        }
        BigDecimal v = de.equals("USD") && a.equals("PEN") ? new BigDecimal("3.5")
                : de.equals("PEN") && a.equals("USD") ? new BigDecimal("0.28571429") : new BigDecimal("2");
        return new ProveedorTasas.Tasa(de, a, v, "2026-11-05", false);
    };

    private FuenteDatos fuente;
    private ServicioMashup servicio;

    @BeforeEach
    void preparar() throws SQLException {
        fuente = BaseDatosPrueba.crearConMashup("mashup" + UUID.randomUUID().toString().replace("-", ""));
        Datos.configurar(fuente, BaseDatosPrueba.RELOJ);
        Datos.configurarTasas(TASAS_FIJAS);
        servicio = new ServicioMashup(new MashupRepositorio(fuente), TASAS_FIJAS);
    }

    @AfterEach
    void limpiar() {
        Datos.restablecer();
    }

    private BigDecimal saldo(String cuenta) throws SQLException {
        try (Connection cn = fuente.obtenerConexion(); Statement st = cn.createStatement();
                ResultSet rs = st.executeQuery("SELECT saldo FROM cuenta WHERE cod_cuenta = '" + cuenta + "'")) {
            rs.next();
            return rs.getBigDecimal(1);
        }
    }

    private int contar(String tabla) throws SQLException {
        try (Connection cn = fuente.obtenerConexion(); Statement st = cn.createStatement(); ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM " + tabla)) {
            rs.next();
            return rs.getInt(1);
        }
    }

    // ---------------------------------------------------------------- conversion
    @Test
    void convierteConLaTasaDelProveedor() {
        Conversion c = servicio.convertir("usd", "PEN", new BigDecimal("100"));
        assertEquals("USD", c.de);
        assertEquals(0, new BigDecimal("350.00").compareTo(c.resultado));
        assertEquals("2026-11-05", c.fecha);
    }

    @Test
    void rechazaMonedasYMontosInvalidos() {
        assertThrows(ReglaNegocio.class, () -> servicio.convertir("USD", "XXX", BigDecimal.TEN));
        assertThrows(ReglaNegocio.class, () -> servicio.convertir("USD", "PEN", BigDecimal.ZERO));
        assertThrows(ReglaNegocio.class, () -> servicio.convertir("USD", "PEN", new BigDecimal("-5")));
        assertThrows(ReglaNegocio.class, () -> servicio.convertir("USD", "PEN", new BigDecimal("1000001")));
    }

    // ---------------------------------------------------------------- agencias y establecimientos
    @Test
    void agenciasSoloListaLasActivas() throws SQLException {
        assertEquals(6, servicio.agencias().size());
        assertTrue(servicio.agencias().stream().noneMatch(a -> a.codigo.equals("AGE007")));
    }

    @Test
    void establecimientosTraenCuentaMonedaYToken() throws SQLException {
        var lista = servicio.establecimientos();
        assertEquals(2, lista.size());
        assertEquals("PEN", lista.get(0).moneda);
        assertEquals(QR_ANDES, lista.get(0).token);
        assertEquals("USD", lista.get(1).moneda);
        assertNotNull(servicio.identificar(QR_MONSTER.toUpperCase()));
        assertNull(servicio.identificar("no-es-un-token"));
        assertNull(servicio.identificar("00000000-0000-0000-0000-000000000000"));
    }

    // ---------------------------------------------------------------- pagos con QR
    @Test
    void pagoEnLaMismaMonedaMueveElDineroYGuardaElPago() throws SQLException {
        ResultadoPago r = servicio.pagar(QR_ANDES, "00100001", new BigDecimal("100"), "pago-0001-aaaa");
        assertEquals(1, r.codigo);
        assertEquals(0, new BigDecimal("6900.00").compareTo(saldo("00100001")));
        assertEquals(0, new BigDecimal("1600.00").compareTo(saldo("00100005")));
        assertEquals(1, contar("pago_qr"));
        assertEquals(0, BigDecimal.ONE.compareTo(r.pago.tasa));
        assertEquals("PEN", r.pago.monedaOrigen);
        assertEquals("Supermercado Los Andes", r.pago.establecimiento);
        // los dos movimientos quedan en el historial de movimientos de siempre
        try (Connection cn = fuente.obtenerConexion(); Statement st = cn.createStatement();
                ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM movimiento WHERE cuenta_referencia IN ('00100005', '00100001') AND fecha = DATE '2026-11-05'")) {
            rs.next();
            assertEquals(2, rs.getInt(1));
        }
    }

    @Test
    void pagoEnOtraMonedaDebitaElEquivalenteSegunLaTasa() throws SQLException {
        // La cuenta 00200001 esta en dolares y el supermercado cobra en soles: 350 PEN = 100 USD (1 USD = 3.5 PEN).
        ResultadoPago r = servicio.pagar(QR_ANDES, "00200001", new BigDecimal("350"), "pago-0002-bbbb");
        assertEquals(1, r.codigo, r.mensaje);
        assertEquals(0, new BigDecimal("100.00").compareTo(r.pago.importeOrigen));
        assertEquals("USD", r.pago.monedaOrigen);
        assertEquals(0, new BigDecimal("350.00").compareTo(r.pago.importeDestino));
        assertEquals(0, new BigDecimal("5900.00").compareTo(saldo("00200001")));
        assertEquals(0, new BigDecimal("1850.00").compareTo(saldo("00100005")));
    }

    @Test
    void repetirLaMismaClaveNoCobraDosVeces() throws SQLException {
        ResultadoPago primero = servicio.pagar(QR_ANDES, "00100001", new BigDecimal("100"), "pago-0003-cccc");
        ResultadoPago segundo = servicio.pagar(QR_ANDES, "00100001", new BigDecimal("100"), "pago-0003-cccc");
        assertEquals(1, segundo.codigo);
        assertTrue(segundo.pago.repetido);
        assertEquals(primero.pago.id, segundo.pago.id);
        assertEquals(0, new BigDecimal("6900.00").compareTo(saldo("00100001")));
        assertEquals(1, contar("pago_qr"));
    }

    @Test
    void laMismaClaveConOtroMontoSeRechaza() throws SQLException {
        servicio.pagar(QR_ANDES, "00100001", new BigDecimal("100"), "pago-0004-dddd");
        ResultadoPago r = servicio.pagar(QR_ANDES, "00100001", new BigDecimal("200"), "pago-0004-dddd");
        assertEquals(422, r.estadoHttp());
        assertEquals(0, new BigDecimal("6900.00").compareTo(saldo("00100001")));
    }

    @Test
    void sinSaldoNoSeMuevePlataNiSeGuardaElPago() throws SQLException {
        ResultadoPago r = servicio.pagar(QR_ANDES, "00100001", new BigDecimal("99999"), "pago-0005-eeee");
        assertEquals(422, r.estadoHttp());
        assertEquals("Saldo insuficiente en la cuenta 00100001.", r.mensaje);
        assertEquals(0, new BigDecimal("7000.00").compareTo(saldo("00100001")));
        assertEquals(0, new BigDecimal("1500.00").compareTo(saldo("00100005")));
        assertEquals(0, contar("pago_qr"));
    }

    @Test
    void validaQrCuentaMontoYClave() {
        assertEquals(422, servicio.pagar("00000000-0000-0000-0000-000000000000", "00100001", BigDecimal.TEN, "pago-0006-ffff").estadoHttp());
        assertEquals(422, servicio.pagar(QR_ANDES, "99999999", BigDecimal.TEN, "pago-0007-gggg").estadoHttp());
        assertEquals(422, servicio.pagar(QR_ANDES, "00100004", BigDecimal.TEN, "pago-0008-hhhh").estadoHttp()); // cuenta ANULADA
        assertEquals(400, servicio.pagar(QR_ANDES, "00100001", BigDecimal.ZERO, "pago-0009-iiii").estadoHttp());
        assertEquals(400, servicio.pagar(QR_ANDES, "00100001", BigDecimal.TEN, "x").estadoHttp());
        assertEquals(400, servicio.pagar(QR_ANDES, " ", BigDecimal.TEN, "pago-0010-jjjj").estadoHttp());
    }

    @Test
    void noSePuedePagarDesdeLaCuentaDelPropioEstablecimiento() throws SQLException {
        assertEquals(422, servicio.pagar(QR_ANDES, "00100005", BigDecimal.TEN, "pago-0011-kkkk").estadoHttp());
        assertEquals(0, contar("pago_qr"));
    }

    @Test
    void historialListaLosPagosDeUnaCuenta() throws SQLException {
        servicio.pagar(QR_ANDES, "00100001", new BigDecimal("10"), "pago-0012-llll");
        servicio.pagar(QR_MONSTER, "00200001", new BigDecimal("5"), "pago-0013-mmmm");
        assertEquals(2, servicio.historial(null).size());
        var h = servicio.historial("00100001");
        assertEquals(1, h.size());
        Pago p = h.get(0);
        assertEquals("EXITOSO", p.estado);
        assertEquals("2026-11-05T12:00", p.fecha);
    }

    // ---------------------------------------------------------------- QR
    @Test
    void qrTieneElFormatoDeEurekaBank() {
        assertEquals("EUREKABANK|PAY|" + QR_ANDES, QrGenerador.contenidoPara(QR_ANDES));
        assertEquals(QR_ANDES, QrGenerador.extraerToken("  EUREKABANK|PAY|" + QR_ANDES.toUpperCase() + " "));
        assertNull(QrGenerador.extraerToken("OTRO|PAY|" + QR_ANDES));
        assertNull(QrGenerador.extraerToken("https://ejemplo.com"));
        assertNull(QrGenerador.extraerToken(null));
        byte[] png = QrGenerador.png(QrGenerador.contenidoPara(QR_ANDES), 200);
        assertArrayEquals(new byte[] {(byte) 0x89, 'P', 'N', 'G'}, java.util.Arrays.copyOf(png, 4));
    }

    // ---------------------------------------------------------------- capa REST
    @Test
    void elRecursoRestAceptaElContenidoCompletoDelQr() {
        MashupResource recurso = new MashupResource();
        Response r = recurso.pagar(new SolicitudPagoQr("EUREKABANK|PAY|" + QR_MONSTER, "00200001", new BigDecimal("12.50"), "pago-0014-nnnn"));
        assertEquals(200, r.getStatus());
        assertEquals(1, ((ResultadoPago) r.getEntity()).codigo);
        assertEquals(400, recurso.pagar(null).getStatus());
        assertEquals(404, recurso.identificar("nada").getStatus());
        assertEquals(200, recurso.identificar(QR_ANDES).getStatus());
        assertEquals(200, recurso.png(QR_ANDES).getStatus());
        assertEquals(404, recurso.png("nada").getStatus());
        assertEquals(400, recurso.convertir("USD", "PEN", "abc").getStatus());
        assertEquals(422, recurso.convertir("USD", "XXX", "10").getStatus());
        assertEquals(200, recurso.convertir("USD", "PEN", "10,5").getStatus());
        assertEquals(200, recurso.agencias().getStatus());
        assertEquals(200, recurso.historial(null).getStatus());
    }
}

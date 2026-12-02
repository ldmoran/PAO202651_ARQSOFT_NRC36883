package ec.edu.monster.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import ec.edu.monster.cliente.EurekaSoap;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Prueba la traduccion SOAP a JSON del mashup contra un servicio SOAP falso (respuestas fijas), sin Payara ni MySQL. */
class MashupSoapJsonTest {

    private static final String NS = "http://ws.eurekabank.monster.edu.ec/";
    private static final String TOKEN = "a3f15d8e-9a21-4e72-8d51-3c7f6b2a91d0";
    private HttpServer servidor;
    private EurekaSoap soap;
    private String ultimaPeticion = "";

    private static String sobre(String operacion, String cuerpo) {
        return "<S:Envelope xmlns:S=\"http://schemas.xmlsoap.org/soap/envelope/\"><S:Body><ns2:" + operacion + "Response xmlns:ns2=\"" + NS + "\">"
                + cuerpo + "</ns2:" + operacion + "Response></S:Body></S:Envelope>";
    }

    @BeforeEach
    void iniciar() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/ws", ex -> {
            ultimaPeticion = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String op = ultimaPeticion.replaceAll("(?s).*<ns:(\\w+) xmlns:ns=.*", "$1");
            String respuesta = switch (op) {
                case "monedasConversion" -> sobre(op, "<moneda><codigo>USD</codigo><nombre>Dólar</nombre></moneda><moneda><codigo>PEN</codigo><nombre>Sol</nombre></moneda>");
                case "convertirMoneda" -> ultimaPeticion.contains("<a>XXX</a>")
                        ? sobre(op, "<resultado><codigo>-1</codigo><mensaje>Moneda no permitida: XXX</mensaje></resultado>")
                        : sobre(op, "<resultado><codigo>1</codigo><mensaje>Conversión realizada</mensaje><conversion><de>USD</de><a>PEN</a><monto>100.00</monto>"
                                + "<tasa>3.5</tasa><resultado>350.00</resultado><fecha>2026-12-01</fecha><obsoleta>false</obsoleta></conversion></resultado>");
                case "traerAgencias" -> sobre(op, "<agencia><codigo>AGE001</codigo><nombre>Centro</nombre><latitud>-0.220164</latitud><longitud>-78.512327</longitud></agencia>");
                case "identificarQr" -> ultimaPeticion.contains(TOKEN)
                        ? sobre(op, "<establecimiento><codigo>E001</codigo><nombre>Supermercado Los Andes</nombre><cuenta>00100005</cuenta><moneda>PEN</moneda><token>" + TOKEN + "</token></establecimiento>")
                        : sobre(op, "");
                case "imagenQr" -> sobre(op, "<png>" + Base64.getEncoder().encodeToString(new byte[] {(byte) 0x89, 'P', 'N', 'G'}) + "</png>");
                case "pagarQr" -> ultimaPeticion.contains("<monto>999</monto>")
                        ? sobre(op, "<resultado><codigo>-1</codigo><mensaje>Saldo insuficiente en la cuenta 00100001.</mensaje></resultado>")
                        : sobre(op, "<resultado><codigo>1</codigo><mensaje>Pago realizado</mensaje><pago><id>7</id><fecha>2026-12-01T10:00</fecha>"
                                + "<establecimiento>Supermercado Los Andes</establecimiento><cuentaOrigen>00100001</cuentaOrigen><cuentaDestino>00100005</cuentaDestino>"
                                + "<importeOrigen>25.50</importeOrigen><monedaOrigen>PEN</monedaOrigen><importeDestino>25.50</importeDestino><monedaDestino>PEN</monedaDestino>"
                                + "<tasa>1</tasa><estado>EXITOSO</estado><repetido>false</repetido></pago></resultado>");
                default -> sobre(op, "");
            };
            byte[] b = respuesta.getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "text/xml; charset=utf-8");
            ex.sendResponseHeaders(200, b.length);
            ex.getResponseBody().write(b);
            ex.close();
        });
        servidor.start();
        soap = new EurekaSoap("http://127.0.0.1:" + servidor.getAddress().getPort() + "/ws");
    }

    @AfterEach
    void detener() {
        servidor.stop(0);
    }

    private static String texto(MashupSoapJson.Respuesta r) {
        return new String(r.cuerpo(), StandardCharsets.UTF_8);
    }

    @Test
    void soloAtiendeLasRutasDelMashup() {
        for (String ok : new String[] {"conversion", "conversion/monedas", "agencias", "establecimientos", "pagos-qr", "cuentas", "qr/" + TOKEN, "qr/" + TOKEN + "/png"}) {
            assertTrue(MashupSoapJson.esRutaMashup(ok), ok);
        }
        for (String mal : new String[] {"login", "qr/../x", "qr/abc", "conversion/x", ""}) {
            assertFalse(MashupSoapJson.esRutaMashup(mal), mal);
        }
    }

    @Test
    void conversionYMonedas() {
        assertEquals("[{\"codigo\":\"USD\",\"nombre\":\"Dólar\"},{\"codigo\":\"PEN\",\"nombre\":\"Sol\"}]",
                texto(MashupSoapJson.atender(soap, "GET", "conversion/monedas", Map.of(), null)));
        MashupSoapJson.Respuesta r = MashupSoapJson.atender(soap, "GET", "conversion", Map.of("de", "USD", "a", "PEN", "monto", "100"), null);
        assertEquals(200, r.estado());
        String json = texto(r);
        assertTrue(json.contains("\"resultado\":350.00") && json.contains("\"tasa\":3.5") && json.contains("\"obsoleta\":false"), json);
        MashupSoapJson.Respuesta mala = MashupSoapJson.atender(soap, "GET", "conversion", Map.of("de", "USD", "a", "XXX", "monto", "5"), null);
        assertEquals(422, mala.estado());
        assertTrue(texto(mala).contains("Moneda no permitida"));
        assertEquals(400, MashupSoapJson.atender(soap, "GET", "conversion", Map.of("de", "USD", "a", "PEN", "monto", "abc"), null).estado());
    }

    @Test
    void agenciasLlevanLasCoordenadasComoNumeros() {
        String json = texto(MashupSoapJson.atender(soap, "GET", "agencias", Map.of(), null));
        assertTrue(json.contains("\"latitud\":-0.220164") && json.contains("\"longitud\":-78.512327"), json);
    }

    @Test
    void qrIdentificaYDevuelvePng() {
        assertEquals(200, MashupSoapJson.atender(soap, "GET", "qr/" + TOKEN, Map.of(), null).estado());
        assertEquals(404, MashupSoapJson.atender(soap, "GET", "qr/00000000-0000-0000-0000-000000000000", Map.of(), null).estado());
        MashupSoapJson.Respuesta png = MashupSoapJson.atender(soap, "GET", "qr/" + TOKEN + "/png", Map.of(), null);
        assertEquals("image/png", png.tipo());
        assertEquals((byte) 0x89, png.cuerpo()[0]);
    }

    @Test
    void pagarTraduceElJsonAlSobreSoap() {
        String cuerpo = "{\"token\":\"" + TOKEN + "\",\"cuentaOrigen\":\"00100001\",\"monto\":25.5,\"claveIdempotencia\":\"pago-abc-12345\"}";
        MashupSoapJson.Respuesta r = MashupSoapJson.atender(soap, "POST", "pagos-qr", Map.of(), cuerpo);
        assertEquals(200, r.estado());
        assertTrue(ultimaPeticion.contains("<codigo>" + TOKEN + "</codigo>") && ultimaPeticion.contains("<monto>25.5</monto>")
                && ultimaPeticion.contains("<claveIdempotencia>pago-abc-12345</claveIdempotencia>"), ultimaPeticion);
        String json = texto(r);
        assertTrue(json.contains("\"codigo\":1") && json.contains("\"id\":7") && json.contains("\"importeOrigen\":25.50") && json.contains("\"repetido\":false"), json);

        MashupSoapJson.Respuesta sinSaldo = MashupSoapJson.atender(soap, "POST", "pagos-qr", Map.of(),
                "{\"token\":\"" + TOKEN + "\",\"cuentaOrigen\":\"00100001\",\"monto\":999,\"claveIdempotencia\":\"pago-abc-67890\"}");
        assertEquals(422, sinSaldo.estado());
        assertTrue(texto(sinSaldo).contains("Saldo insuficiente"));
        assertEquals(400, MashupSoapJson.atender(soap, "POST", "pagos-qr", Map.of(), "no es json").estado());
        assertEquals(400, MashupSoapJson.atender(soap, "POST", "pagos-qr", Map.of(), "{\"monto\":\"abc\"}").estado());
    }

    @Test
    void elTextoDelUsuarioSeEscapaEnElXml() {
        MashupSoapJson.atender(soap, "GET", "pagos-qr", Map.of("cuenta", "<x>&"), null);
        assertTrue(ultimaPeticion.contains("<cuenta>&lt;x&gt;&amp;</cuenta>"), ultimaPeticion);
    }
}

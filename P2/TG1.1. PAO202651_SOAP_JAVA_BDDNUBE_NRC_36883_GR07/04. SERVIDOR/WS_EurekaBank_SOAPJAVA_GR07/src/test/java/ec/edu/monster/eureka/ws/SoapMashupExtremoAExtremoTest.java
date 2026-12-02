package ec.edu.monster.eureka.ws;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ec.edu.monster.eureka.BaseDatosPrueba;
import ec.edu.monster.eureka.db.FuenteDatos;
import ec.edu.monster.eureka.integracion.ProveedorTasas;
import ec.edu.monster.eureka.repositorios.EurekaRepositorio;
import ec.edu.monster.eureka.repositorios.MashupRepositorio;
import ec.edu.monster.eureka.servicios.ServicioEureka;
import ec.edu.monster.eureka.servicios.ServicioMashup;
import jakarta.xml.ws.Endpoint;
import java.math.BigDecimal;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Publica WSEurekaBank con el mashup (tasas fijas, sin internet) y llama las nuevas operaciones por SOAP, como los clientes. */
class SoapMashupExtremoAExtremoTest {

    private static final String NS = "http://ws.eurekabank.monster.edu.ec/";
    private static final String QR_ANDES = "a3f15d8e-9a21-4e72-8d51-3c7f6b2a91d0";
    private static Endpoint endpoint;
    private static String url;

    @BeforeAll
    static void publicar() throws Exception {
        int puerto;
        try (ServerSocket s = new ServerSocket(0)) {
            puerto = s.getLocalPort();
        }
        url = "http://localhost:" + puerto + "/WSEurekaBank";
        FuenteDatos fuente = BaseDatosPrueba.crearConMashup("eureka_soap_mashup");
        ProveedorTasas tasas = (de, a) -> new ProveedorTasas.Tasa(de, a, de.equals(a) ? BigDecimal.ONE : de.equals("USD") ? new BigDecimal("3.5") : new BigDecimal("0.28571429"), "2026-11-05", false);
        endpoint = Endpoint.publish(url, new WSEurekaBank(new ServicioEureka(new EurekaRepositorio(fuente)),
                new ServicioMashup(new MashupRepositorio(fuente), tasas)));
    }

    @AfterAll
    static void detener() {
        endpoint.stop();
    }

    private static String llamar(String operacion, String parametros) throws Exception {
        String sobre = "<soapenv:Envelope xmlns:soapenv=\"http://schemas.xmlsoap.org/soap/envelope/\"><soapenv:Body>"
                + "<ns:" + operacion + " xmlns:ns=\"" + NS + "\">" + parametros + "</ns:" + operacion + ">"
                + "</soapenv:Body></soapenv:Envelope>";
        HttpRequest req = HttpRequest.newBuilder(URI.create(url)).header("Content-Type", "text/xml; charset=utf-8")
                .POST(HttpRequest.BodyPublishers.ofString(sobre)).build();
        HttpResponse<String> resp = HttpClient.newHttpClient().send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode(), resp.body());
        return resp.body();
    }

    @Test
    void convertirMoneda() throws Exception {
        String r = llamar("convertirMoneda", "<de>USD</de><a>PEN</a><monto>100</monto>");
        assertTrue(r.contains("<codigo>1</codigo>") && r.contains("<resultado>350.00</resultado>"), r);
        String mala = llamar("convertirMoneda", "<de>USD</de><a>XXX</a><monto>100</monto>");
        assertTrue(mala.contains("<codigo>-1</codigo>") && mala.contains("Moneda no permitida"), mala);
    }

    @Test
    void agenciasYEstablecimientos() throws Exception {
        String ag = llamar("traerAgencias", "");
        assertTrue(ag.contains("<codigo>AGE001</codigo>") && !ag.contains("AGE007"), ag);
        String es = llamar("traerEstablecimientos", "");
        assertTrue(es.contains("Supermercado Los Andes") && es.contains(QR_ANDES), es);
    }

    @Test
    void identificarQrAceptaElContenidoCompleto() throws Exception {
        String r = llamar("identificarQr", "<codigo>EUREKABANK|PAY|" + QR_ANDES + "</codigo>");
        assertTrue(r.contains("Supermercado Los Andes") && r.contains("<moneda>PEN</moneda>"), r);
        assertTrue(!llamar("identificarQr", "<codigo>nada</codigo>").contains("Supermercado"));
    }

    @Test
    void imagenQrDevuelveUnPngEnBase64() throws Exception {
        String r = llamar("imagenQr", "<codigo>" + QR_ANDES + "</codigo>");
        assertTrue(r.contains("<png>iVBORw0KGgo"), r.substring(0, Math.min(300, r.length())));
    }

    @Test
    void pagarQrYNoCobrarDosVeces() throws Exception {
        String cuerpo = "<codigo>" + QR_ANDES + "</codigo><cuentaOrigen>00100002</cuentaOrigen><monto>40.5</monto>"
                + "<claveIdempotencia>soap-pago-0001</claveIdempotencia>";
        String r = llamar("pagarQr", cuerpo);
        assertTrue(r.contains("<codigo>1</codigo>") && r.contains("<importeOrigen>40.50</importeOrigen>"), r);
        String otra = llamar("pagarQr", cuerpo);
        assertTrue(otra.contains("<repetido>true</repetido>"), otra);
        String h = llamar("historialPagosQr", "<cuenta>00100002</cuenta>");
        assertEquals(1, h.split("<pago>").length - 1, h);
        String sinSaldo = llamar("pagarQr", "<codigo>" + QR_ANDES + "</codigo><cuentaOrigen>00100002</cuentaOrigen><monto>999999</monto>"
                + "<claveIdempotencia>soap-pago-0002</claveIdempotencia>");
        assertTrue(sinSaldo.contains("<codigo>-1</codigo>") && sinSaldo.contains("Saldo insuficiente"), sinSaldo);
    }
}

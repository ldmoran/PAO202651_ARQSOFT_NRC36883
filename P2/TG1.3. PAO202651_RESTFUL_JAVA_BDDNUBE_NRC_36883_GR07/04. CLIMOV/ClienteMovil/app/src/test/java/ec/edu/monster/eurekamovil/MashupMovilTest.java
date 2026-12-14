package ec.edu.monster.eurekamovil;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import ec.edu.monster.eurekamovil.controlador.ApiLocal;
import ec.edu.monster.eurekamovil.modelo.RestClient;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import okio.Buffer;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/** Mashup en el movil: el puente reenvia conversion, pagos QR y agencias al servidor REST (con sesion iniciada). */
public class MashupMovilTest {

    private static final String TOKEN = "a3f15d8e-9a21-4e72-8d51-3c7f6b2a91d0";

    private MockWebServer server;
    private ApiLocal api;

    @Before
    public void iniciar() throws Exception {
        server = new MockWebServer();
        server.start();
        api = new ApiLocal();
        server.enqueue(new MockResponse().setBody("{\"resultado\":true,\"mensaje\":\"ok\"}"));
        ApiLocal.Respuesta login = api.atender("POST", "login",
                "{\"servidor\":\"" + server.url("/api") + "\",\"usuario\":\"lmoran\",\"contrasena\":\"Eureka2026!\"}");
        assertEquals(200, login.estado);
        server.takeRequest();
    }

    @After
    public void parar() throws Exception {
        server.shutdown();
    }

    @Test
    public void reenviaLaConversionConSuConsulta() throws Exception {
        server.enqueue(new MockResponse().setBody("{\"de\":\"USD\",\"a\":\"PEN\",\"resultado\":35.00}"));
        ApiLocal.Respuesta r = api.atender("GET", "conversion?de=USD&a=PEN&monto=10", "");
        assertEquals(200, r.estado);
        assertTrue(r.json.contains("35.00"));
        assertEquals("/api/conversion?de=USD&a=PEN&monto=10", server.takeRequest().getPath());
    }

    @Test
    public void pagaConPostYRespetaElEstadoDelServidor() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(422).setBody("{\"codigo\":-1,\"mensaje\":\"Saldo insuficiente\"}"));
        ApiLocal.Respuesta r = api.atender("POST", "pagos-qr", "{\"token\":\"x\"}");
        assertEquals(422, r.estado);
        assertTrue(r.json.contains("Saldo insuficiente"));
        RecordedRequest pedido = server.takeRequest();
        assertEquals("POST", pedido.getMethod());
        assertEquals("/api/pagos-qr", pedido.getPath());
        assertTrue(pedido.getBody().readUtf8().contains("\"token\":\"x\""));
    }

    @Test
    public void elQrVuelveComoBase64() {
        byte[] png = {(byte) 0x89, 'P', 'N', 'G'};
        server.enqueue(new MockResponse().setHeader("Content-Type", "image/png").setBody(new Buffer().write(png)));
        ApiLocal.Respuesta r = api.atender("GET", "qr/" + TOKEN + "/png", "");
        assertEquals(200, r.estado);
        assertEquals("{\"png\":\"" + java.util.Base64.getEncoder().encodeToString(png) + "\"}", r.json);
    }

    @Test
    public void rechazaRutasYMetodosFueraDelMashup() {
        assertEquals(404, api.atender("GET", "admin/secreto", "").estado);
        assertEquals(404, api.atender("GET", "conversion?de=USD&a=PEN&monto=1;rm", "").estado);
        assertEquals(405, api.atender("POST", "agencias", "{}").estado);
    }

    @Test
    public void sinSesionDa401() {
        assertEquals(401, new ApiLocal().atender("GET", "agencias", "").estado);
    }

    @Test
    public void reenviarDevuelveEstadoYCuerpoCrudos() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(404).setBody("{\"mensaje\":\"no\"}"));
        RestClient.Cruda c = new RestClient(server.url("/api").toString()).reenviar("GET", "agencias", null);
        assertEquals(404, c.estado);
        assertEquals("{\"mensaje\":\"no\"}", new String(c.cuerpo, java.nio.charset.StandardCharsets.UTF_8));
    }
}

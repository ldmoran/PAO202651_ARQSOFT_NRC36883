package ec.edu.monster.clienteweb.controlador;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Validacion de la direccion del servidor que se escribe en el login (solo http/https con host). */
class ApiServletTest {

    @Test
    void urlVaciaUsaLaDelDescriptor() {
        assertEquals("", ApiServlet.urlValida(""));
        assertEquals("", ApiServlet.urlValida("   "));
    }

    @Test
    void aceptaHttpYHttps() {
        assertEquals("http://192.168.0.10:8080/REST_EurekaBank_Java_GR07/api/", ApiServlet.urlValida(" http://192.168.0.10:8080/REST_EurekaBank_Java_GR07/api/ "));
        assertEquals("https://servidor/api/", ApiServlet.urlValida("https://servidor/api/"));
    }

    @Test
    void rechazaOtrosEsquemasYTextoSinHost() {
        assertNull(ApiServlet.urlValida("file:///etc/passwd"));
        assertNull(ApiServlet.urlValida("ftp://servidor/api/"));
        assertNull(ApiServlet.urlValida("no es una url"));
        assertNull(ApiServlet.urlValida("http://"));
    }

    @Test
    void soloReenviaLasRutasDelMashup() {
        String token = "a3f15d8e-9a21-4e72-8d51-3c7f6b2a91d0";
        for (String ok : new String[] {"conversion", "conversion/monedas", "agencias", "establecimientos", "pagos-qr", "qr/" + token, "qr/" + token + "/png"}) {
            assertTrue(ApiServlet.RUTAS_MASHUP.matcher(ok).matches(), ok);
        }
        for (String mal : new String[] {"sesion/login", "movimientos", "qr/../sesion", "qr/abc", "agencias/../cuentas", "conversion/x", ""}) {
            assertFalse(ApiServlet.RUTAS_MASHUP.matcher(mal).matches(), mal);
        }
    }
}

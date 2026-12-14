package ec.edu.monster.eurekabank.movil;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import ec.edu.monster.eurekabank.movil.controlador.MashupSoapJson;
import ec.edu.monster.eurekabank.movil.modelo.EurekaSoap;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import javax.xml.parsers.DocumentBuilderFactory;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.w3c.dom.Element;

/** El puente del mashup en el movil: rutas tipo REST a operaciones SOAP, con respuestas del servidor simuladas. */
public class MashupSoapJsonTest {

    private static final String TOKEN = "a3f15d8e-9a21-4e72-8d51-3c7f6b2a91d0";
    private static final String NS = "http://ws.eurekabank.monster.edu.ec/";

    /** Servicio SOAP simulado: devuelve XML fijo por operacion y recuerda los parametros recibidos. */
    private static class Falso extends EurekaSoap {
        final Map<String, String> respuestas = new HashMap<>();
        String ultimaOperacion = "";
        String ultimosParametros = "";

        Falso() {
            super("http://localhost/WSEurekaBank");
        }

        @Override
        public Element operacion(String operacion, String parametrosXml) {
            ultimaOperacion = operacion;
            ultimosParametros = parametrosXml;
            String cuerpo = respuestas.getOrDefault(operacion, "");
            String xml = "<ns:" + operacion + "Response xmlns:ns=\"" + NS + "\">" + cuerpo + "</ns:" + operacion + "Response>";
            try {
                DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
                f.setNamespaceAware(true);
                return f.newDocumentBuilder().parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8))).getDocumentElement();
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }
    }

    @Test
    public void convierteYDevuelveNumerosComoNumeros() throws Exception {
        Falso s = new Falso();
        s.respuestas.put("convertirMoneda", "<resultado><codigo>1</codigo><mensaje>ok</mensaje><conversion><de>USD</de><a>PEN</a>"
                + "<monto>10.00</monto><tasa>3.5</tasa><resultado>35.00</resultado><fecha>2026-12-01</fecha><obsoleta>false</obsoleta></conversion></resultado>");
        MashupSoapJson.Respuesta r = MashupSoapJson.atender(s, "GET", "conversion?de=USD&a=PEN&monto=10", "");
        assertEquals(200, r.estado);
        JSONObject o = new JSONObject(r.json);
        assertEquals(35.0, o.getDouble("resultado"), 0.001);
        assertEquals(false, o.getBoolean("obsoleta"));
        assertEquals("PEN", o.getString("a"));
        assertTrue(s.ultimosParametros.contains("<de>USD</de>") && s.ultimosParametros.contains("<monto>10</monto>"));
    }

    @Test
    public void unErrorDelServidorEs422ConSuMensaje() throws Exception {
        Falso s = new Falso();
        s.respuestas.put("convertirMoneda", "<resultado><codigo>-1</codigo><mensaje>Moneda no permitida: ZZZ</mensaje></resultado>");
        MashupSoapJson.Respuesta r = MashupSoapJson.atender(s, "GET", "conversion?de=USD&a=ZZZ&monto=5", "");
        assertEquals(422, r.estado);
        assertEquals("Moneda no permitida: ZZZ", new JSONObject(r.json).getString("mensaje"));
        assertEquals(400, MashupSoapJson.atender(s, "GET", "conversion?de=USD&a=PEN&monto=abc", "").estado);
    }

    @Test
    public void listaAgenciasConCoordenadasNumericas() throws Exception {
        Falso s = new Falso();
        s.respuestas.put("traerAgencias", "<agencia><codigo>AGE001</codigo><nombre>Centro</nombre><latitud>-0.220164</latitud><longitud>-78.512327</longitud></agencia>"
                + "<agencia><codigo>AGE002</codigo><nombre>Norte</nombre><latitud>-0.15182</latitud><longitud>-78.48412</longitud></agencia>");
        JSONArray a = new JSONArray(MashupSoapJson.atender(s, "GET", "agencias", "").json);
        assertEquals(2, a.length());
        assertEquals(-0.220164, a.getJSONObject(0).getDouble("latitud"), 1e-9);
        assertEquals("Norte", a.getJSONObject(1).getString("nombre"));
    }

    @Test
    public void elQrSeIdentificaYSeDibuja() throws Exception {
        Falso s = new Falso();
        s.respuestas.put("identificarQr", "<establecimiento><codigo>E001</codigo><nombre>Los Andes</nombre><token>" + TOKEN + "</token></establecimiento>");
        assertEquals("E001", new JSONObject(MashupSoapJson.atender(s, "GET", "qr/" + TOKEN, "").json).getString("codigo"));
        s.respuestas.put("imagenQr", "<png>iVBORw0KGgo=</png>");
        assertEquals("iVBORw0KGgo=", new JSONObject(MashupSoapJson.atender(s, "GET", "qr/" + TOKEN + "/png", "").json).getString("png"));
        s.respuestas.put("imagenQr", "<png></png>");
        assertEquals(404, MashupSoapJson.atender(s, "GET", "qr/" + TOKEN + "/png", "").estado);
    }

    @Test
    public void pagaYDevuelveElComprobante() throws Exception {
        Falso s = new Falso();
        s.respuestas.put("pagarQr", "<resultado><codigo>1</codigo><mensaje>Pago realizado</mensaje><pago><id>7</id><importeOrigen>12.50</importeOrigen>"
                + "<monedaOrigen>PEN</monedaOrigen><tasa>1</tasa><repetido>false</repetido></pago></resultado>");
        MashupSoapJson.Respuesta r = MashupSoapJson.atender(s, "POST", "pagos-qr",
                "{\"token\":\"EUREKABANK|PAY|" + TOKEN + "\",\"cuentaOrigen\":\"00100001\",\"monto\":12.5,\"claveIdempotencia\":\"pago-abc12345\"}");
        assertEquals(200, r.estado);
        JSONObject pago = new JSONObject(r.json).getJSONObject("pago");
        assertEquals(7, pago.getInt("id"));
        assertEquals("7", String.valueOf(pago.get("id")));
        assertEquals(12.5, pago.getDouble("importeOrigen"), 0.001);
        assertTrue(s.ultimosParametros.contains("<monto>12.5</monto>") && s.ultimosParametros.contains("<cuentaOrigen>00100001</cuentaOrigen>"));
        s.respuestas.put("pagarQr", "<resultado><codigo>-1</codigo><mensaje>Saldo insuficiente</mensaje></resultado>");
        assertEquals(422, MashupSoapJson.atender(s, "POST", "pagos-qr", "{\"token\":\"x\",\"cuentaOrigen\":\"1\",\"monto\":5,\"claveIdempotencia\":\"k\"}").estado);
        assertEquals(400, MashupSoapJson.atender(s, "POST", "pagos-qr", "{\"monto\":\"5\"}").estado);
    }

    @Test
    public void rechazaRutasYMetodosFueraDelMashup() {
        Falso s = new Falso();
        assertEquals(404, MashupSoapJson.atender(s, "GET", "admin/secreto", "").estado);
        assertEquals(404, MashupSoapJson.atender(s, "GET", "conversion?de=USD;rm", "").estado);
        assertEquals(405, MashupSoapJson.atender(s, "POST", "agencias", "{}").estado);
    }
}

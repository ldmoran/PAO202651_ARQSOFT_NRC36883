package ec.edu.monster.viajecitos;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/** Cliente SOAP del Web Service de Aerolineas Condor: arma el sobre XML, lo envia y lee la respuesta. */
public class SoapClient {
    public static final String NS = "http://ws.aerolineascondor.monster.edu.ec/";
    public static final String RUTA = "/WS_Aerolineas_SOAPJAVA_GR07/WSAerolineas";
    /** Elementos que siempre son listas, aunque llegue uno solo. */
    private static final Set<String> LISTAS = Set.of("ciudades", "vuelos", "cuotas", "compras", "movimientos",
            "monedas", "agencias", "pagos", "boletos", "ocupados");

    private final String url;

    public SoapClient(String servidor) {
        this.url = normalizar(servidor);
    }

    public String url() { return url; }

    /** Acepta "192.168.1.5", "192.168.1.5:8080" o la direccion completa del servicio. */
    public static String normalizar(String s) {
        String u = s == null || s.isBlank() ? "localhost" : s.trim();
        if (!u.matches("(?i)https?://.*")) u = "http://" + u;
        u = u.replaceAll("\\?wsdl$", "").replaceAll("/+$", "");
        if (u.matches("(?i)https?://[^/:]+")) u += ":8080";
        if (u.matches("(?i)https?://[^/]+")) u += RUTA;
        return u;
    }

    /** Llama una operacion. Devuelve el elemento return como Map (o null si la operacion no devuelve nada). */
    @SuppressWarnings("unchecked")
    public Map<String, Object> llamar(String operacion, Map<String, Object> parametros) throws ServicioException {
        if (!operacion.matches("[A-Za-z]+")) throw new ServicioException("Operacion no valida.");
        StringBuilder x = new StringBuilder("<S:Envelope xmlns:S=\"http://schemas.xmlsoap.org/soap/envelope/\"><S:Body>")
                .append("<n:").append(operacion).append(" xmlns:n=\"").append(NS).append("\">");
        for (Map.Entry<String, Object> p : parametros.entrySet()) xml(x, p.getKey(), p.getValue());
        x.append("</n:").append(operacion).append("></S:Body></S:Envelope>");
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(60000);
            c.setDoOutput(true);
            c.setRequestMethod("POST");
            c.setRequestProperty("Content-Type", "text/xml; charset=utf-8");
            c.setRequestProperty("SOAPAction", "\"\"");
            try (OutputStream o = c.getOutputStream()) {
                o.write(x.toString().getBytes(StandardCharsets.UTF_8));
            }
            int estado = c.getResponseCode();
            InputStream in = estado < 400 ? c.getInputStream() : c.getErrorStream();
            byte[] cuerpo = in == null ? new byte[0] : leerTodo(in);
            if (estado != 200 && estado != 500) throw new ServicioException("El servidor respondio HTTP " + estado + ". Revise la direccion.");
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setNamespaceAware(true);
            Element raiz = f.newDocumentBuilder().parse(new ByteArrayInputStream(cuerpo)).getDocumentElement();
            Node fault = raiz.getElementsByTagNameNS("*", "faultstring").item(0);
            if (fault != null) throw new ServicioException(fault.getTextContent());
            Node ret = raiz.getElementsByTagName("return").item(0);
            if (ret == null) return null;
            Object o = valor((Element) ret);
            return o instanceof Map ? (Map<String, Object>) o : new LinkedHashMap<>();
        } catch (ServicioException e) {
            throw e;
        } catch (IOException e) {
            throw new ServicioException("No se pudo conectar con Aerolineas Condor (" + url + ").");
        } catch (Exception e) {
            throw new ServicioException("Respuesta no valida del servidor.");
        }
    }

    private static byte[] leerTodo(InputStream in) throws IOException {
        try (InputStream i = in) {
            java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = i.read(buf)) > 0; ) b.write(buf, 0, n);
            return b.toByteArray();
        }
    }

    private static void xml(StringBuilder x, String nombre, Object v) {
        if (v == null || !nombre.matches("[A-Za-z]+")) return;
        if (v instanceof List<?> l) {
            for (Object o : l) xml(x, nombre, o);
            return;
        }
        x.append('<').append(nombre).append('>');
        if (v instanceof Map<?, ?> m) {
            for (Map.Entry<?, ?> e : m.entrySet()) xml(x, String.valueOf(e.getKey()), e.getValue());
        } else {
            x.append(v.toString().replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"));
        }
        x.append("</").append(nombre).append('>');
    }

    @SuppressWarnings("unchecked")
    private static Object valor(Element e) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (Node n = e.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (!(n instanceof Element h)) continue;
            String k = h.getLocalName();
            if (LISTAS.contains(k)) ((List<Object>) m.computeIfAbsent(k, x -> new ArrayList<>())).add(valor(h));
            else m.put(k, valor(h));
        }
        return m.isEmpty() ? e.getTextContent() : m;
    }
}

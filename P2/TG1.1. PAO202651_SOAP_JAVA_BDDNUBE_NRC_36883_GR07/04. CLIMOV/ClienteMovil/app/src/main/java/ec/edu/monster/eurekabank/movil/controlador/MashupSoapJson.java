package ec.edu.monster.eurekabank.movil.controlador;

import ec.edu.monster.eurekabank.movil.modelo.EurekaSoap;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * Traduce las llamadas del mashup que hace la interfaz (rutas tipo REST: conversion, agencias, qr, pagos-qr...) a operaciones
 * SOAP de EurekaBank y devuelve la respuesta en JSON. Asi la misma interfaz (mashup.js) sirve con cualquier servidor SOAP
 * (Java o .NET): los dos publican el mismo contrato.
 */
public final class MashupSoapJson {

    /** Estado HTTP y cuerpo JSON de una respuesta. */
    public static final class Respuesta {
        public final int estado;
        public final String json;

        Respuesta(int estado, String json) {
            this.estado = estado;
            this.json = json;
        }
    }

    private static final Pattern RUTA = Pattern.compile("conversion(/monedas)?|agencias|establecimientos|pagos-qr|cuentas|qr/[0-9a-fA-F-]{36}(/png)?");
    private static final Pattern CONSULTA = Pattern.compile("[A-Za-z0-9=&%.,_-]*");
    private static final Set<String> NUMEROS = new HashSet<>(Arrays.asList(
            "latitud", "longitud", "tasa", "monto", "resultado", "importeOrigen", "importeDestino", "id"));
    private static final Set<String> BOOLEANOS = new HashSet<>(Arrays.asList("obsoleta", "repetido"));

    private MashupSoapJson() {
    }

    /** Atiende una llamada. "rutaCompleta" puede traer la consulta (conversion?de=USD&a=PEN&monto=10). */
    public static Respuesta atender(EurekaSoap soap, String metodo, String rutaCompleta, String cuerpo) {
        String ruta = rutaCompleta;
        String consulta = "";
        int q = rutaCompleta.indexOf('?');
        if (q >= 0) {
            ruta = rutaCompleta.substring(0, q);
            consulta = rutaCompleta.substring(q + 1);
        }
        if (!RUTA.matcher(ruta).matches() || !CONSULTA.matcher(consulta).matches()) {
            return error(404, "Recurso no encontrado");
        }
        if (!"GET".equals(metodo) && !("POST".equals(metodo) && ruta.equals("pagos-qr"))) {
            return error(405, "Método no permitido");
        }
        try {
            switch (ruta) {
                case "cuentas":
                    return cuentas(soap);
                case "conversion/monedas":
                    return lista(soap.operacion("monedasConversion", ""), "moneda");
                case "conversion":
                    return convertir(soap, consulta);
                case "agencias":
                    return lista(soap.operacion("traerAgencias", ""), "agencia");
                case "establecimientos":
                    return lista(soap.operacion("traerEstablecimientos", ""), "establecimiento");
                case "pagos-qr":
                    return "POST".equals(metodo) ? pagar(soap, cuerpo)
                            : lista(soap.operacion("historialPagosQr", "<cuenta>" + esc(parametro(consulta, "cuenta")) + "</cuenta>"), "pago");
                default: {
                    String[] partes = ruta.split("/");
                    return partes.length == 3 ? png(soap, partes[1]) : identificar(soap, partes[1]);
                }
            }
        } catch (EurekaSoap.ServicioNoDisponible e) {
            return error(502, e.getMessage());
        } catch (JSONException | RuntimeException e) {
            return error(500, "Error inesperado");
        }
    }

    // ------------------------------------------------------------------ operaciones
    private static Respuesta cuentas(EurekaSoap soap) throws JSONException {
        JSONArray a = new JSONArray();
        for (EurekaSoap.Cuenta c : soap.cuentas()) {
            a.put(new JSONObject().put("codigo", c.codigo).put("nombreCliente", c.nombreCliente).put("saldo", c.saldo)
                    .put("estado", c.estado).put("moneda", c.moneda).put("emailCliente", c.email).put("telefonoCliente", c.telefono));
        }
        return new Respuesta(200, a.toString());
    }

    private static Respuesta convertir(EurekaSoap soap, String consulta) throws JSONException {
        BigDecimal monto;
        try {
            monto = new BigDecimal(parametro(consulta, "monto").replace(',', '.'));
        } catch (NumberFormatException e) {
            return error(400, "El monto debe ser un número");
        }
        Element r = primero(soap.operacion("convertirMoneda", "<de>" + esc(parametro(consulta, "de")) + "</de><a>" + esc(parametro(consulta, "a"))
                + "</a><monto>" + monto.toPlainString() + "</monto>"), "resultado");
        if (r == null) {
            return error(502, "Respuesta inesperada del servicio");
        }
        if (!"1".equals(hijo(r, "codigo"))) {
            return error(422, hijo(r, "mensaje"));
        }
        Element c = primero(r, "conversion");
        return c == null ? error(502, "Respuesta inesperada del servicio") : new Respuesta(200, registro(c).toString());
    }

    private static Respuesta identificar(EurekaSoap soap, String token) throws JSONException {
        Element e = primero(soap.operacion("identificarQr", "<codigo>" + esc(token) + "</codigo>"), "establecimiento");
        return e == null || hijo(e, "token").isEmpty() ? error(404, "El código QR no es válido o ya no está vigente")
                : new Respuesta(200, registro(e).toString());
    }

    /** El QR viaja como {"png":"base64"}: la interfaz arma el data URL. */
    private static Respuesta png(EurekaSoap soap, String token) throws JSONException {
        Element e = primero(soap.operacion("imagenQr", "<codigo>" + esc(token) + "</codigo>"), "png");
        String base64 = e == null ? "" : e.getTextContent().trim();
        if (base64.isEmpty()) {
            return error(404, "El código QR no es válido o ya no está vigente");
        }
        // se normaliza (el servidor puede partir el base64 en lineas)
        String limpio = Base64.getEncoder().encodeToString(Base64.getMimeDecoder().decode(base64.getBytes(StandardCharsets.UTF_8)));
        return new Respuesta(200, new JSONObject().put("png", limpio).toString());
    }

    private static Respuesta pagar(EurekaSoap soap, String cuerpo) throws JSONException {
        JSONObject o;
        try {
            o = new JSONObject(cuerpo == null || cuerpo.trim().isEmpty() ? "{}" : cuerpo);
        } catch (JSONException e) {
            return error(400, "El cuerpo de la solicitud no es un JSON válido");
        }
        Object m = o.opt("monto");
        if (!(m instanceof Number)) {
            return error(400, "El monto debe ser un número");
        }
        BigDecimal monto = new BigDecimal(m.toString());
        Element r = primero(soap.operacion("pagarQr", "<codigo>" + esc(o.optString("token", "")) + "</codigo><cuentaOrigen>"
                + esc(o.optString("cuentaOrigen", "")) + "</cuentaOrigen><monto>" + monto.toPlainString() + "</monto><claveIdempotencia>"
                + esc(o.optString("claveIdempotencia", "")) + "</claveIdempotencia>"), "resultado");
        if (r == null) {
            return error(502, "Respuesta inesperada del servicio");
        }
        String codigo = hijo(r, "codigo");
        JSONObject salida = new JSONObject().put("codigo", codigo.isEmpty() ? -1 : Integer.parseInt(codigo)).put("mensaje", hijo(r, "mensaje"));
        Element pago = primero(r, "pago");
        if (pago != null) {
            salida.put("pago", registro(pago));
        }
        return new Respuesta("1".equals(codigo) ? 200 : 422, salida.toString());
    }

    // ------------------------------------------------------------------ XML a JSON
    private static Respuesta lista(Element respuesta, String etiqueta) throws JSONException {
        JSONArray a = new JSONArray();
        for (Element e : descendientes(respuesta, etiqueta)) {
            a.put(registro(e));
        }
        return new Respuesta(200, a.toString());
    }

    /** Cada hijo simple del elemento pasa a ser un campo; los de NUMEROS y BOOLEANOS salen como numero o booleano. */
    private static JSONObject registro(Element e) throws JSONException {
        JSONObject o = new JSONObject();
        for (Node n = e.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (!(n instanceof Element) || tieneElementos((Element) n)) {
                continue;
            }
            String nombre = nombre(n);
            String valor = n.getTextContent().trim();
            if (NUMEROS.contains(nombre) && !valor.isEmpty()) {
                try {
                    o.put(nombre, numero(new BigDecimal(valor)));
                    continue;
                } catch (NumberFormatException ignorado) {
                    // se deja como texto
                }
            }
            if (BOOLEANOS.contains(nombre)) {
                o.put(nombre, "true".equalsIgnoreCase(valor));
            } else if (valor.isEmpty() && "true".equals(((Element) n).getAttributeNS("http://www.w3.org/2001/XMLSchema-instance", "nil"))) {
                o.put(nombre, JSONObject.NULL);
            } else {
                o.put(nombre, valor);
            }
        }
        return o;
    }

    /** Enteros salen como long (id) y el resto como double: asi no aparecen notaciones como 1E+1. */
    private static Object numero(BigDecimal v) {
        BigDecimal s = v.stripTrailingZeros();
        return s.scale() <= 0 && s.precision() - s.scale() < 18 ? (Object) s.longValue() : (Object) v.doubleValue();
    }

    private static boolean tieneElementos(Element e) {
        for (Node n = e.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (n instanceof Element) {
                return true;
            }
        }
        return false;
    }

    private static String nombre(Node n) {
        return n.getLocalName() != null ? n.getLocalName() : n.getNodeName();
    }

    private static Element primero(Element raiz, String nombre) {
        List<Element> l = descendientes(raiz, nombre);
        return l.isEmpty() ? null : l.get(0);
    }

    private static List<Element> descendientes(Element raiz, String nombre) {
        List<Element> lista = new ArrayList<>();
        NodeList todos = raiz.getElementsByTagName("*");
        for (int i = 0; i < todos.getLength(); i++) {
            if (nombre.equals(nombre(todos.item(i)))) {
                lista.add((Element) todos.item(i));
            }
        }
        return lista;
    }

    private static String hijo(Element padre, String nombre) {
        for (Node n = padre.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (n instanceof Element && nombre.equals(nombre(n))) {
                return n.getTextContent().trim();
            }
        }
        return "";
    }

    // ------------------------------------------------------------------ utilidades
    private static String parametro(String consulta, String nombre) {
        for (String par : consulta.split("&")) {
            int i = par.indexOf('=');
            if (i > 0 && par.substring(0, i).equals(nombre)) {
                try {
                    return java.net.URLDecoder.decode(par.substring(i + 1), "UTF-8");
                } catch (java.io.UnsupportedEncodingException e) {
                    return "";
                }
            }
        }
        return "";
    }

    private static String esc(String s) {
        return (s == null ? "" : s).replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    public static Respuesta error(int estado, String mensaje) {
        try {
            return new Respuesta(estado, new JSONObject().put("codigo", -1).put("mensaje", mensaje == null ? "" : mensaje).toString());
        } catch (JSONException e) {
            return new Respuesta(estado, "{\"codigo\":-1}");
        }
    }
}

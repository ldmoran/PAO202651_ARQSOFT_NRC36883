package ec.edu.monster.web;

import ec.edu.monster.cliente.EurekaSoap;
import jakarta.json.Json;
import jakarta.json.JsonArrayBuilder;
import jakarta.json.JsonObject;
import jakarta.json.JsonObjectBuilder;
import jakarta.json.JsonStructure;
import jakarta.json.JsonValue;
import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * Traduce las llamadas del mashup que hace el navegador (rutas tipo REST: conversion, agencias, qr, pagos-qr...) a operaciones
 * SOAP de EurekaBank y devuelve la respuesta en JSON. Asi la misma interfaz (js/mashup.js) sirve con cualquier servidor
 * SOAP (Java o .NET): los dos publican el mismo contrato.
 */
public final class MashupSoapJson {

    /** Respuesta lista para escribir en el navegador. */
    public record Respuesta(int estado, String tipo, byte[] cuerpo) {
    }

    private static final String JSON = "application/json;charset=UTF-8";
    private static final Pattern TOKEN = Pattern.compile("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");
    private static final Set<String> NUMEROS = Set.of("latitud", "longitud", "tasa", "monto", "resultado", "importeOrigen", "importeDestino", "id");
    private static final Set<String> BOOLEANOS = Set.of("obsoleta", "repetido");

    private MashupSoapJson() {
    }

    public static boolean esRutaMashup(String ruta) {
        return ruta.matches("conversion(/monedas)?|agencias|establecimientos|pagos-qr|cuentas|qr/[0-9a-fA-F-]{36}(/png)?");
    }

    /** Atiende una llamada. "parametros" trae la cadena de consulta ya decodificada; "cuerpo" el JSON de un POST. */
    public static Respuesta atender(EurekaSoap soap, String metodo, String ruta, Map<String, String> parametros, String cuerpo) {
        switch (ruta) {
            case "cuentas":
                return cuentas(soap);
            case "conversion/monedas":
                return lista(soap.operacion("monedasConversion", ""), "moneda");
            case "conversion":
                return convertir(soap, parametros);
            case "agencias":
                return lista(soap.operacion("traerAgencias", ""), "agencia");
            case "establecimientos":
                return lista(soap.operacion("traerEstablecimientos", ""), "establecimiento");
            case "pagos-qr":
                return "POST".equals(metodo) ? pagar(soap, cuerpo)
                        : lista(soap.operacion("historialPagosQr", "<cuenta>" + esc(parametros.getOrDefault("cuenta", "")) + "</cuenta>"), "pago");
            default:
                if (ruta.startsWith("qr/")) {
                    String[] partes = ruta.split("/");
                    return partes.length == 3 ? png(soap, partes[1]) : identificar(soap, partes[1]);
                }
                return error(404, "Recurso no encontrado");
        }
    }

    // ------------------------------------------------------------------ operaciones
    private static Respuesta cuentas(EurekaSoap soap) {
        JsonArrayBuilder a = Json.createArrayBuilder();
        for (EurekaSoap.Cuenta c : soap.cuentas()) {
            a.add(Json.createObjectBuilder().add("codigo", c.codigo).add("nombreCliente", c.nombreCliente).add("saldo", BigDecimal.valueOf(c.saldo))
                    .add("estado", c.estado).add("moneda", c.moneda).add("emailCliente", c.email).add("telefonoCliente", c.telefono));
        }
        return json(200, a.build());
    }

    private static Respuesta convertir(EurekaSoap soap, Map<String, String> p) {
        double monto;
        try {
            monto = Double.parseDouble(p.getOrDefault("monto", "").replace(',', '.'));
        } catch (NumberFormatException e) {
            return error(400, "El monto debe ser un número");
        }
        Element r = primero(soap.operacion("convertirMoneda", "<de>" + esc(p.getOrDefault("de", "")) + "</de><a>" + esc(p.getOrDefault("a", ""))
                + "</a><monto>" + BigDecimal.valueOf(monto).toPlainString() + "</monto>"), "resultado");
        if (r == null) {
            return error(502, "Respuesta inesperada del servicio");
        }
        if (!"1".equals(hijo(r, "codigo"))) {
            return error(422, hijo(r, "mensaje"));
        }
        Element c = primero(r, "conversion");
        return c == null ? error(502, "Respuesta inesperada del servicio") : json(200, registro(c));
    }

    private static Respuesta identificar(EurekaSoap soap, String token) {
        Element e = primero(soap.operacion("identificarQr", "<codigo>" + esc(token) + "</codigo>"), "establecimiento");
        return e == null || hijo(e, "token").isEmpty() ? error(404, "El código QR no es válido o ya no está vigente") : json(200, registro(e));
    }

    private static Respuesta png(EurekaSoap soap, String token) {
        Element e = primero(soap.operacion("imagenQr", "<codigo>" + esc(token) + "</codigo>"), "png");
        String base64 = e == null ? "" : e.getTextContent().trim();
        if (base64.isEmpty()) {
            return error(404, "El código QR no es válido o ya no está vigente");
        }
        return new Respuesta(200, "image/png", Base64.getMimeDecoder().decode(base64));
    }

    private static Respuesta pagar(EurekaSoap soap, String cuerpo) {
        JsonObject o;
        try (var lector = Json.createReader(new StringReader(cuerpo == null || cuerpo.isBlank() ? "{}" : cuerpo))) {
            o = lector.readObject();
        } catch (RuntimeException e) {
            return error(400, "El cuerpo de la solicitud no es un JSON válido");
        }
        BigDecimal monto;
        try {
            monto = o.containsKey("monto") && o.get("monto").getValueType() == JsonValue.ValueType.NUMBER ? o.getJsonNumber("monto").bigDecimalValue() : null;
        } catch (RuntimeException e) {
            monto = null;
        }
        if (monto == null) {
            return error(400, "El monto debe ser un número");
        }
        Element r = primero(soap.operacion("pagarQr", "<codigo>" + esc(texto(o, "token")) + "</codigo><cuentaOrigen>" + esc(texto(o, "cuentaOrigen"))
                + "</cuentaOrigen><monto>" + monto.toPlainString() + "</monto><claveIdempotencia>" + esc(texto(o, "claveIdempotencia"))
                + "</claveIdempotencia>"), "resultado");
        if (r == null) {
            return error(502, "Respuesta inesperada del servicio");
        }
        JsonObjectBuilder salida = Json.createObjectBuilder().add("codigo", Integer.parseInt(hijo(r, "codigo").isEmpty() ? "-1" : hijo(r, "codigo")))
                .add("mensaje", hijo(r, "mensaje"));
        Element pago = primero(r, "pago");
        if (pago != null) {
            salida.add("pago", registro(pago));
        }
        return new Respuesta("1".equals(hijo(r, "codigo")) ? 200 : 422, JSON, salida.build().toString().getBytes(StandardCharsets.UTF_8));
    }

    // ------------------------------------------------------------------ XML a JSON
    private static Respuesta lista(Element respuesta, String etiqueta) {
        JsonArrayBuilder a = Json.createArrayBuilder();
        for (Element e : descendientes(respuesta, etiqueta)) {
            a.add(registro(e));
        }
        return json(200, a.build());
    }

    /** Cada hijo simple del elemento pasa a ser un campo; los de la lista NUMEROS y BOOLEANOS salen como numero o booleano. */
    private static JsonObject registro(Element e) {
        JsonObjectBuilder o = Json.createObjectBuilder();
        for (Node n = e.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (!(n instanceof Element) || tieneElementos((Element) n)) {
                continue;
            }
            String nombre = nombre(n);
            String valor = n.getTextContent().trim();
            if (NUMEROS.contains(nombre) && !valor.isEmpty()) {
                try {
                    o.add(nombre, new BigDecimal(valor));
                    continue;
                } catch (NumberFormatException ignorado) {
                    // se deja como texto
                }
            }
            if (BOOLEANOS.contains(nombre)) {
                o.add(nombre, "true".equalsIgnoreCase(valor));
            } else if (valor.isEmpty() && nilo((Element) n)) {
                o.addNull(nombre);
            } else {
                o.add(nombre, valor);
            }
        }
        return o.build();
    }

    private static boolean nilo(Element e) {
        return "true".equals(e.getAttributeNS("http://www.w3.org/2001/XMLSchema-instance", "nil"));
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

    /** Primer descendiente (o el propio elemento) con ese nombre local. */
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

    // ------------------------------------------------------------------ salida
    private static String texto(JsonObject o, String campo) {
        return o.containsKey(campo) && o.get(campo).getValueType() == JsonValue.ValueType.STRING ? o.getString(campo) : "";
    }

    private static String esc(String s) {
        return (s == null ? "" : s).replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static Respuesta json(int estado, JsonStructure j) {
        return new Respuesta(estado, JSON, j.toString().getBytes(StandardCharsets.UTF_8));
    }

    public static Respuesta error(int estado, String mensaje) {
        return json(estado, Json.createObjectBuilder().add("codigo", -1).add("mensaje", mensaje == null ? "" : mensaje).build());
    }
}

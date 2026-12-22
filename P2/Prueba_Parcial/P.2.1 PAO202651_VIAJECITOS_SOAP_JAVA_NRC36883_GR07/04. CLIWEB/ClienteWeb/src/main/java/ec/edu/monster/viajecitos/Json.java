package ec.edu.monster.viajecitos;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Lectura y escritura minima de JSON (la usa la interfaz HTML para hablar con el cliente SOAP). */
public final class Json {
    private final String s;
    private int i;

    private Json(String s) { this.s = s; }

    public static Object leer(String texto) {
        return texto == null || texto.isBlank() ? new LinkedHashMap<String, Object>() : new Json(texto).valor();
    }

    public static String escribir(Object o) {
        StringBuilder sb = new StringBuilder();
        escribir(sb, o);
        return sb.toString();
    }

    private static void escribir(StringBuilder sb, Object o) {
        if (o == null) sb.append("null");
        else if (o instanceof Map<?, ?> m) {
            sb.append('{');
            String sep = "";
            for (Map.Entry<?, ?> e : m.entrySet()) {
                sb.append(sep);
                escribir(sb, String.valueOf(e.getKey()));
                sb.append(':');
                escribir(sb, e.getValue());
                sep = ",";
            }
            sb.append('}');
        } else if (o instanceof List<?> l) {
            sb.append('[');
            String sep = "";
            for (Object x : l) {
                sb.append(sep);
                escribir(sb, x);
                sep = ",";
            }
            sb.append(']');
        } else if (o instanceof Number || o instanceof Boolean) sb.append(o);
        else {
            sb.append('"');
            for (char c : o.toString().toCharArray()) {
                if (c == '"' || c == '\\') sb.append('\\').append(c);
                else if (c < 32 || c == 0x2028 || c == 0x2029) sb.append(String.format("\\u%04x", (int) c));
                else sb.append(c);
            }
            sb.append('"');
        }
    }

    private Object valor() {
        espacios();
        char c = s.charAt(i);
        if (c == '{') {
            i++;
            Map<String, Object> m = new LinkedHashMap<>();
            for (espacios(); s.charAt(i) != '}'; espacios()) {
                String k = (String) valor();
                espacios();
                i++; // :
                m.put(k, valor());
                espacios();
                if (s.charAt(i) == ',') i++;
            }
            i++;
            return m;
        }
        if (c == '[') {
            i++;
            List<Object> l = new ArrayList<>();
            for (espacios(); s.charAt(i) != ']'; espacios()) {
                l.add(valor());
                espacios();
                if (s.charAt(i) == ',') i++;
            }
            i++;
            return l;
        }
        if (c == '"') {
            StringBuilder sb = new StringBuilder();
            for (i++; s.charAt(i) != '"'; i++) {
                char x = s.charAt(i);
                if (x == '\\') {
                    x = s.charAt(++i);
                    switch (x) {
                        case 'n' -> x = '\n';
                        case 't' -> x = '\t';
                        case 'r' -> x = '\r';
                        case 'b' -> x = '\b';
                        case 'f' -> x = '\f';
                        case 'u' -> {
                            x = (char) Integer.parseInt(s.substring(i + 1, i + 5), 16);
                            i += 4;
                        }
                        default -> { }
                    }
                }
                sb.append(x);
            }
            i++;
            return sb.toString();
        }
        int ini = i;
        while (i < s.length() && ",}] \n\r\t".indexOf(s.charAt(i)) < 0) i++;
        String t = s.substring(ini, i);
        return switch (t) {
            case "null" -> null;
            case "true" -> Boolean.TRUE;
            case "false" -> Boolean.FALSE;
            default -> new java.math.BigDecimal(t);
        };
    }

    private void espacios() {
        while (Character.isWhitespace(s.charAt(i))) i++;
    }
}

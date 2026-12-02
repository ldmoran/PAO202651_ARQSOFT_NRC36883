package ec.edu.monster.eureka.integracion;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Cliente de Frankfurter (https://frankfurter.dev, tipos de cambio publicos y sin llave).
 * Guarda cada tasa 15 minutos; si el servicio falla reintenta y, como ultimo recurso, usa la ultima
 * tasa guardada si tiene menos de 24 horas (la respuesta se marca como obsoleta).
 */
public class FrankfurterClient implements ProveedorTasas {

    private static final String BASE = "https://api.frankfurter.dev/v2/rate/";
    private static final long VIGENCIA_MS = 15 * 60_000L;
    private static final long MAXIMA_EDAD_MS = 24 * 3_600_000L;
    private static final Pattern RATE = Pattern.compile("\"rate\"\\s*:\\s*([0-9]+(?:\\.[0-9]+)?)");
    private static final Pattern FECHA = Pattern.compile("\"date\"\\s*:\\s*\"([0-9-]{10})\"");
    private static final Pattern ISO = Pattern.compile("[A-Z]{3}");

    private record Guardada(Tasa tasa, long momento) {
    }

    private final Map<String, Guardada> cache = new ConcurrentHashMap<>();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();
    private final String base;

    public FrankfurterClient() {
        this(BASE);
    }

    FrankfurterClient(String base) {
        this.base = base.endsWith("/") ? base : base + "/";
    }

    @Override
    public Tasa obtener(String de, String a) {
        if (!ISO.matcher(de).matches() || !ISO.matcher(a).matches()) {
            throw new IllegalArgumentException("Codigo de moneda no valido");
        }
        if (de.equals(a)) {
            return new Tasa(de, a, BigDecimal.ONE, null, false);
        }
        String clave = de + a;
        long ahora = System.currentTimeMillis();
        Guardada g = cache.get(clave);
        if (g != null && ahora - g.momento() < VIGENCIA_MS) {
            return g.tasa();
        }
        for (int intento = 0; intento < 2; intento++) {
            try {
                Tasa nueva = consultar(de, a);
                cache.put(clave, new Guardada(nueva, ahora));
                return nueva;
            } catch (IOException | RuntimeException e) {
                // se reintenta una vez y luego se usa la copia guardada
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        if (g != null && ahora - g.momento() < MAXIMA_EDAD_MS) {
            Tasa t = g.tasa();
            return new Tasa(t.de(), t.a(), t.valor(), t.fecha(), true);
        }
        throw new TasaNoDisponibleException("El servicio de tipos de cambio no responde. Intente de nuevo en unos minutos.");
    }

    private Tasa consultar(String de, String a) throws IOException, InterruptedException {
        HttpRequest req = HttpRequest.newBuilder(URI.create(base + de.toLowerCase() + "/" + a.toLowerCase()))
                .timeout(Duration.ofSeconds(6)).header("Accept", "application/json").GET().build();
        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() != 200) {
            throw new IOException("Frankfurter respondio " + resp.statusCode());
        }
        Matcher m = RATE.matcher(resp.body());
        if (!m.find()) {
            throw new IOException("Respuesta sin tasa");
        }
        BigDecimal valor = new BigDecimal(m.group(1));
        if (valor.signum() <= 0) {
            throw new IOException("Tasa no valida");
        }
        Matcher f = FECHA.matcher(resp.body());
        return new Tasa(de, a, valor, f.find() ? f.group(1) : null, false);
    }
}

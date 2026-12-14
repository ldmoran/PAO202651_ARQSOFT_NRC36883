package com.eurekabank.integration;

import com.eurekabank.dto.Vistas.TasaCambio;
import com.eurekabank.service.NegocioException;
import com.eurekabank.service.ServicioNoDisponibleException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/**
 * Cliente de la API REST publica Frankfurter (https://frankfurter.dev), sin clave.
 *
 * Buenas practicas de un mashup que depende de un tercero:
 *  - tiempos de espera cortos (conexion 3 s, respuesta 5 s);
 *  - hasta 3 intentos con pausa creciente, solo ante fallos transitorios (red, 429, 5xx);
 *  - cache de tasas (15 min); si la API cae, se responde con la ultima tasa conocida (maximo 24 h) y se avisa;
 *  - la fecha de referencia de la tasa siempre se informa.
 */
public class FrankfurterClient implements ExchangeRateProvider {

    private static final Logger LOG = Logger.getLogger(FrankfurterClient.class.getName());
    private static final Pattern CODIGO = Pattern.compile("^[A-Z]{3}$");
    private static final Duration VIGENCIA_CACHE = Duration.ofMinutes(15);
    private static final Duration VIGENCIA_RESPALDO = Duration.ofHours(24);
    private static final int INTENTOS = 3;

    /** Monedas de respaldo para poder mostrar los selectores aunque la API no responda. */
    private static final Map<String, String> RESPALDO = new LinkedHashMap<>();

    static {
        RESPALDO.put("USD", "Dólar estadounidense");
        RESPALDO.put("EUR", "Euro");
        RESPALDO.put("GBP", "Libra esterlina");
        RESPALDO.put("JPY", "Yen japonés");
        RESPALDO.put("CHF", "Franco suizo");
        RESPALDO.put("CAD", "Dólar canadiense");
        RESPALDO.put("AUD", "Dólar australiano");
        RESPALDO.put("MXN", "Peso mexicano");
        RESPALDO.put("BRL", "Real brasileño");
        RESPALDO.put("COP", "Peso colombiano");
        RESPALDO.put("CLP", "Peso chileno");
        RESPALDO.put("PEN", "Sol peruano");
        RESPALDO.put("ARS", "Peso argentino");
        RESPALDO.put("CNY", "Yuan chino");
        RESPALDO.put("INR", "Rupia india");
    }

    private record EntradaCache(TasaCambio tasa, Instant obtenida) {
    }

    private final HttpClient http;
    private final ObjectMapper mapper = new ObjectMapper();
    private final String base;
    private final Map<String, EntradaCache> cache = new ConcurrentHashMap<>();
    private volatile Map<String, String> monedas;
    private volatile Instant monedasObtenidas = Instant.EPOCH;

    public FrankfurterClient(String urlBase) {
        this(urlBase, HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).followRedirects(HttpClient.Redirect.NORMAL).build());
    }

    FrankfurterClient(String urlBase, HttpClient http) {
        this.base = urlBase.endsWith("/") ? urlBase.substring(0, urlBase.length() - 1) : urlBase;
        this.http = http;
    }

    @Override
    public String nombre() {
        return "Frankfurter";
    }

    @Override
    public TasaCambio obtenerTasa(String origen, String destino) {
        String de = normalizar(origen);
        String a = normalizar(destino);
        if (de.equals(a)) {
            return new TasaCambio(de, a, BigDecimal.ONE, LocalDate.now(), false, false);
        }
        String clave = de + ">" + a;
        EntradaCache guardada = cache.get(clave);
        Instant ahora = Instant.now();
        if (guardada != null && Duration.between(guardada.obtenida(), ahora).compareTo(VIGENCIA_CACHE) < 0) {
            return marcar(guardada.tasa(), true, false);
        }
        try {
            JsonNode json = pedir("/rate/" + de + "/" + a);
            BigDecimal tasa = json.path("rate").decimalValue();
            if (tasa.signum() <= 0) {
                throw new IOException("La API devolvio una tasa invalida");
            }
            LocalDate fecha = LocalDate.parse(json.path("date").asText());
            TasaCambio nueva = new TasaCambio(de, a, tasa, fecha, false, false);
            cache.put(clave, new EntradaCache(nueva, ahora));
            return nueva;
        } catch (NegocioException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            LOG.log(Level.WARNING, "Frankfurter no respondio ({0}): {1}", new Object[]{clave, e.toString()});
            if (guardada != null && Duration.between(guardada.obtenida(), ahora).compareTo(VIGENCIA_RESPALDO) < 0) {
                return marcar(guardada.tasa(), true, true);
            }
            throw new ServicioNoDisponibleException("El servicio de tasas de cambio no está disponible en este momento. Intente de nuevo más tarde.");
        }
    }

    @Override
    public Map<String, String> monedasDisponibles() {
        Map<String, String> actual = monedas;
        if (actual != null && Duration.between(monedasObtenidas, Instant.now()).compareTo(Duration.ofHours(24)) < 0) {
            return actual;
        }
        try {
            JsonNode json = pedir("/currencies");
            Map<String, String> nuevas = new TreeMap<>();
            for (JsonNode m : json) {
                // la API tambien lista criptomonedas y metales: solo se ofrecen monedas de curso legal
                if ("currency".equals(m.path("type").asText())) {
                    String codigo = m.path("iso_code").asText();
                    if (CODIGO.matcher(codigo).matches()) {
                        nuevas.put(codigo, m.path("name").asText(codigo));
                    }
                }
            }
            if (nuevas.size() >= 2) {
                monedas = nuevas;
                monedasObtenidas = Instant.now();
                return nuevas;
            }
        } catch (IOException | RuntimeException e) {
            LOG.log(Level.WARNING, "No se pudo leer la lista de monedas: {0}", e.toString());
        }
        return actual != null ? actual : RESPALDO;
    }

    private static TasaCambio marcar(TasaCambio t, boolean enCache, boolean obsoleta) {
        return new TasaCambio(t.origen(), t.destino(), t.tasa(), t.fecha(), enCache, obsoleta);
    }

    private static String normalizar(String codigo) {
        String c = codigo == null ? "" : codigo.trim().toUpperCase();
        if (!CODIGO.matcher(c).matches()) {
            throw new NegocioException("MONEDA", "Código de moneda no válido: «" + (codigo == null ? "" : codigo.replaceAll("[^A-Za-z]", "")) + "».");
        }
        return c;
    }

    /** GET con reintentos limitados. Lanza NegocioException si la API dice que la moneda no existe. */
    private JsonNode pedir(String ruta) throws IOException {
        IOException ultimo = null;
        for (int intento = 1; intento <= INTENTOS; intento++) {
            try {
                HttpRequest peticion = HttpRequest.newBuilder(URI.create(base + ruta))
                        .timeout(Duration.ofSeconds(5)).header("Accept", "application/json")
                        .header("User-Agent", "EurekaBank-Mashup/1.0").GET().build();
                HttpResponse<String> respuesta = http.send(peticion, HttpResponse.BodyHandlers.ofString());
                int estado = respuesta.statusCode();
                if (estado == 200) {
                    return mapper.readTree(respuesta.body());
                }
                if (estado == 404 || estado == 422) {
                    throw new NegocioException("MONEDA", "La API de cambio no admite esa moneda o esa combinación de monedas.");
                }
                if (estado == 429 || estado >= 500) {
                    ultimo = new IOException("HTTP " + estado);
                } else {
                    throw new IOException("HTTP " + estado);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("Consulta interrumpida", e);
            } catch (IOException e) {
                ultimo = e;
            }
            if (intento < INTENTOS) {
                try {
                    Thread.sleep(250L * intento);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IOException("Consulta interrumpida", e);
                }
            }
        }
        throw ultimo != null ? ultimo : new IOException("Sin respuesta");
    }
}

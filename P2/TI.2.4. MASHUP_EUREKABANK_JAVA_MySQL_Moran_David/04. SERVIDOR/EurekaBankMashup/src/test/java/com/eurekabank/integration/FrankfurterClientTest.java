package com.eurekabank.integration;

import com.eurekabank.dto.Vistas.TasaCambio;
import com.eurekabank.service.NegocioException;
import com.eurekabank.service.ServicioNoDisponibleException;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pruebas de la integracion con la API REST externa (API01 a API06 e INT03 del taller) contra un servidor
 * local que imita a Frankfurter: sin internet, sin depender de un tercero.
 */
class FrankfurterClientTest {

    private HttpServer servidor;
    private final AtomicInteger llamadas = new AtomicInteger();
    private volatile int estado = 200;
    private volatile String cuerpo = "{\"date\":\"2026-11-24\",\"base\":\"USD\",\"quote\":\"EUR\",\"rate\":0.86}";
    private FrankfurterClient cliente;

    @BeforeEach
    void iniciar() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/v2/rate/", ex -> {
            llamadas.incrementAndGet();
            byte[] bytes = cuerpo.getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json");
            ex.sendResponseHeaders(estado, bytes.length);
            ex.getResponseBody().write(bytes);
            ex.close();
        });
        servidor.createContext("/v2/currencies", ex -> {
            String json = "[{\"iso_code\":\"USD\",\"name\":\"US Dollar\",\"type\":\"currency\"},"
                    + "{\"iso_code\":\"EUR\",\"name\":\"Euro\",\"type\":\"currency\"},"
                    + "{\"iso_code\":\"BTC\",\"name\":\"Bitcoin\",\"type\":\"crypto\"},"
                    + "{\"iso_code\":\"XAU\",\"name\":\"Gold\",\"type\":\"metal\"}]";
            byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(200, bytes.length);
            ex.getResponseBody().write(bytes);
            ex.close();
        });
        servidor.start();
        cliente = new FrankfurterClient("http://127.0.0.1:" + servidor.getAddress().getPort() + "/v2");
    }

    @AfterEach
    void detener() {
        servidor.stop(0);
    }

    @Test
    void api01_consultaUsdAEurYDevuelveLaTasaConSuFecha() {
        TasaCambio t = cliente.obtenerTasa("USD", "EUR");
        assertEquals(new BigDecimal("0.86"), t.tasa());
        assertEquals(LocalDate.of(2026, 11, 24), t.fecha());
        assertFalse(t.enCache());
    }

    @Test
    void api06_monedasIgualesDevuelvenElImporteOriginalSinLlamarALaApi() {
        TasaCambio t = cliente.obtenerTasa("USD", "usd");
        assertEquals(BigDecimal.ONE, t.tasa());
        assertEquals(0, llamadas.get());
    }

    @Test
    void api04_monedaNoAdmitidaDaUnErrorControlado() {
        estado = 404;
        cuerpo = "{\"message\":\"not found\"}";
        assertThrows(NegocioException.class, () -> cliente.obtenerTasa("USD", "ZZZ"));
        assertEquals(1, llamadas.get(), "un 404 no se reintenta");
        assertThrows(NegocioException.class, () -> cliente.obtenerTasa("US1", "EUR"));
        assertThrows(NegocioException.class, () -> cliente.obtenerTasa("../../etc", "EUR"));
    }

    @Test
    void laSegundaConsultaSale_delCacheSinLlamarALaApi() {
        cliente.obtenerTasa("USD", "EUR");
        TasaCambio otra = cliente.obtenerTasa("USD", "EUR");
        assertTrue(otra.enCache());
        assertEquals(1, llamadas.get());
    }

    @Test
    void api05_siLaApiFallaSeReintentaYSinCacheSeInformaQueNoEstaDisponible() {
        estado = 503;
        assertThrows(ServicioNoDisponibleException.class, () -> cliente.obtenerTasa("USD", "GBP"));
        assertEquals(3, llamadas.get(), "3 intentos y se rinde");
    }

    @Test
    void siLaApiSeRecuperaEnElSegundoIntentoLaConsultaTieneExito() {
        estado = 500;
        new Thread(() -> {
            try {
                Thread.sleep(150);
            } catch (InterruptedException ignorada) {
                Thread.currentThread().interrupt();
            }
            estado = 200;
        }).start();
        TasaCambio t = cliente.obtenerTasa("USD", "EUR");
        assertEquals(new BigDecimal("0.86"), t.tasa());
        assertTrue(llamadas.get() >= 2);
    }

    @Test
    void respuestaInvalidaSeTrataComoServicioNoDisponible() {
        cuerpo = "{\"date\":\"2026-11-24\",\"rate\":-3}";
        assertThrows(ServicioNoDisponibleException.class, () -> cliente.obtenerTasa("USD", "CAD"));
        cuerpo = "esto no es json";
        assertThrows(ServicioNoDisponibleException.class, () -> cliente.obtenerTasa("USD", "JPY"));
    }

    @Test
    void soloSeOfrecenMonedasDeCursoLegal() {
        Map<String, String> monedas = cliente.monedasDisponibles();
        assertEquals(2, monedas.size());
        assertTrue(monedas.containsKey("USD") && monedas.containsKey("EUR"));
        assertFalse(monedas.containsKey("BTC"));
    }

    @Test
    void sinApiLaListaDeMonedasUsaElRespaldo() {
        servidor.stop(0);
        Map<String, String> monedas = cliente.monedasDisponibles();
        assertTrue(monedas.containsKey("USD") && monedas.containsKey("EUR") && monedas.size() >= 10);
    }
}

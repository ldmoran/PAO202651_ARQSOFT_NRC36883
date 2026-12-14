package com.eurekabank.service;

import com.eurekabank.dto.Vistas.ConversionVista;
import com.eurekabank.dto.Vistas.CuentaConEquivalente;
import com.eurekabank.dto.Vistas.CuentaVista;
import com.eurekabank.dto.Vistas.TasaCambio;
import com.eurekabank.integration.ExchangeRateProvider;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** RF08/RF09 e INT01 a INT04: el saldo propio combinado con la tasa de una API externa (falsa en las pruebas). */
class ConversionServiceTest {

    private static ExchangeRateProvider proveedor(boolean disponible) {
        return new ExchangeRateProvider() {
            @Override
            public TasaCambio obtenerTasa(String origen, String destino) {
                if (!disponible) {
                    throw new ServicioNoDisponibleException("API caída");
                }
                BigDecimal tasa = origen.equals(destino) ? BigDecimal.ONE : new BigDecimal("0.86");
                return new TasaCambio(origen, destino, tasa, LocalDate.of(2026, 11, 24), false, false);
            }

            @Override
            public Map<String, String> monedasDisponibles() {
                return Map.of("USD", "Dólar", "EUR", "Euro");
            }

            @Override
            public String nombre() {
                return "Falso";
            }
        };
    }

    private static CuentaVista cuenta(String numero, String saldo, String moneda) {
        return new CuentaVista(1L, numero, "AHORROS", new BigDecimal(saldo), moneda, "ACTIVA", "Juan Pérez");
    }

    @Test
    void api03_convertir100DolaresAEuros() {
        ConversionVista c = new ConversionService(proveedor(true)).convertir(new BigDecimal("100"), "usd", "eur");
        assertEquals(new BigDecimal("86.00"), c.resultado());
        assertEquals(LocalDate.of(2026, 11, 24), c.tasa().fecha(), "se informa la fecha de la tasa");
    }

    @Test
    void int02_saldoConvertidoRedondeadoAlCentavo() {
        List<CuentaConEquivalente> r = new ConversionService(proveedor(true)).equivalentes(List.of(cuenta("1", "2700.00", "USD")), "EUR");
        assertEquals(new BigDecimal("2322.00"), r.get(0).equivalente());
        assertNull(r.get(0).aviso());
    }

    @Test
    void int03_conLaApiCaidaElSaldoSeMuestraIgualConUnAviso() {
        List<CuentaConEquivalente> r = new ConversionService(proveedor(false)).equivalentes(List.of(cuenta("1", "2700.00", "USD")), "EUR");
        assertNull(r.get(0).equivalente());
        assertNotNull(r.get(0).aviso());
        assertEquals(new BigDecimal("2700.00"), r.get(0).cuenta().saldo(), "el saldo propio no depende de la API");
    }

    @Test
    void laConversionNuncaModificaImportesInvalidos() {
        ConversionService servicio = new ConversionService(proveedor(true));
        assertThrows(NegocioException.class, () -> servicio.convertir(new BigDecimal("-1"), "USD", "EUR"));
        assertThrows(NegocioException.class, () -> servicio.convertir(new BigDecimal("1"), "dolares", "EUR"));
    }
}

package com.eurekabank.integration;

import com.eurekabank.dto.Vistas.TasaCambio;

import java.util.Map;

/**
 * Proveedor de tasas de cambio. EurekaBank depende de esta interfaz y no de un servicio concreto:
 * si manana se cambia Frankfurter por otro proveedor, solo se escribe otra implementacion.
 */
public interface ExchangeRateProvider {

    /** Tasa para convertir 1 unidad de {@code origen} en {@code destino} (codigos ISO de 3 letras). */
    TasaCambio obtenerTasa(String origen, String destino);

    /** Monedas que se pueden convertir: codigo ISO -> nombre. */
    Map<String, String> monedasDisponibles();

    /** Nombre del proveedor, para mostrarlo como fuente de los datos. */
    String nombre();
}

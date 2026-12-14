package com.eurekabank.service;

import com.eurekabank.dto.Vistas.ConversionVista;
import com.eurekabank.dto.Vistas.CuentaConEquivalente;
import com.eurekabank.dto.Vistas.CuentaVista;
import com.eurekabank.dto.Vistas.TasaCambio;
import com.eurekabank.integration.ExchangeRateProvider;
import com.eurekabank.util.Validacion;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Parte "mashup" de EurekaBank (RF08 y RF09): une el saldo propio (MySQL) con la tasa de una API externa.
 * La conversion es solo informativa: nunca modifica saldos.
 */
public class ConversionService {

    private final ExchangeRateProvider proveedor;

    public ConversionService(ExchangeRateProvider proveedor) {
        this.proveedor = proveedor;
    }

    public Map<String, String> monedas() {
        return proveedor.monedasDisponibles();
    }

    public String fuente() {
        return proveedor.nombre();
    }

    public ConversionVista convertir(BigDecimal importe, String origen, String destino) {
        BigDecimal valor = Validacion.validarImporte(importe);
        String de = Validacion.moneda(origen);
        String a = Validacion.moneda(destino);
        TasaCambio tasa = proveedor.obtenerTasa(de, a);
        return new ConversionVista(valor, de, a, aplicar(valor, tasa), tasa);
    }

    /** Saldo de cada cuenta expresado en la moneda elegida. Si la API falla, las cuentas se muestran igual con un aviso. */
    public List<CuentaConEquivalente> equivalentes(List<CuentaVista> cuentas, String monedaDestino) {
        String destino = Validacion.moneda(monedaDestino);
        Map<String, TasaCambio> tasas = new HashMap<>();
        Map<String, String> fallos = new HashMap<>();
        List<CuentaConEquivalente> resultado = new ArrayList<>();
        for (CuentaVista c : cuentas) {
            String origen = c.moneda();
            if (!tasas.containsKey(origen) && !fallos.containsKey(origen)) {
                try {
                    tasas.put(origen, proveedor.obtenerTasa(origen, destino));
                } catch (ServicioNoDisponibleException | NegocioException e) {
                    fallos.put(origen, e.getMessage());
                }
            }
            TasaCambio tasa = tasas.get(origen);
            if (tasa == null) {
                resultado.add(new CuentaConEquivalente(c, null, destino, null, fallos.get(origen)));
            } else {
                resultado.add(new CuentaConEquivalente(c, aplicar(c.saldo(), tasa), destino, tasa, null));
            }
        }
        return resultado;
    }

    private static BigDecimal aplicar(BigDecimal importe, TasaCambio tasa) {
        return importe.multiply(tasa.tasa()).setScale(2, RoundingMode.HALF_UP);
    }
}

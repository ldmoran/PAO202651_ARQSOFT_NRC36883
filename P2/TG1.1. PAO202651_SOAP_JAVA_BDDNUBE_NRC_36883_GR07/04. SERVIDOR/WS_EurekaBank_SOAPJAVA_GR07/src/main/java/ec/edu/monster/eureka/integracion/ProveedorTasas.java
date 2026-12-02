package ec.edu.monster.eureka.integracion;

import java.math.BigDecimal;

/** Origen de los tipos de cambio. En produccion es Frankfurter; las pruebas usan uno fijo. */
public interface ProveedorTasas {

    /** Tasa de cambio: cuantas unidades de "a" valen 1 unidad de "de". */
    record Tasa(String de, String a, BigDecimal valor, String fecha, boolean obsoleta) {
    }

    /** @throws TasaNoDisponibleException si no hay forma de obtener la tasa (sin red y sin copia reciente) */
    Tasa obtener(String de, String a);

    class TasaNoDisponibleException extends RuntimeException {
        public TasaNoDisponibleException(String mensaje) {
            super(mensaje);
        }
    }
}

package ec.edu.monster.eureka.modelos;

import java.math.BigDecimal;

/** Respuestas JSON del mashup (conversion de moneda, pagos con QR y agencias). Solo datos, sin logica. */
public final class Mashup {

    private Mashup() {
    }

    public static class Moneda {
        public String codigo;
        public String nombre;

        public Moneda() {
        }

        public Moneda(String codigo, String nombre) {
            this.codigo = codigo;
            this.nombre = nombre;
        }
    }

    public static class Conversion {
        public String de;
        public String a;
        public BigDecimal monto;
        public BigDecimal tasa;
        public BigDecimal resultado;
        public String fecha;
        /** true si el proveedor no respondio y se uso la ultima tasa guardada (maximo 24 h). */
        public boolean obsoleta;
    }

    public static class Agencia {
        public String codigo;
        public String nombre;
        public String direccion;
        public String ciudad;
        public String telefono;
        public String horario;
        public String servicios;
        public double latitud;
        public double longitud;
    }

    public static class Establecimiento {
        public String codigo;
        public String nombre;
        public String cuenta;
        /** Codigo ISO de la moneda de la cuenta del establecimiento (PEN, USD). */
        public String moneda;
        public String token;
    }

    public static class Pago {
        public int id;
        public String fecha;
        public String establecimiento;
        public String cuentaOrigen;
        public String cuentaDestino;
        public BigDecimal importeOrigen;
        public String monedaOrigen;
        public BigDecimal importeDestino;
        public String monedaDestino;
        public BigDecimal tasa;
        public String estado;
        /** true si la solicitud ya se habia procesado antes (misma clave de idempotencia): no se cobro de nuevo. */
        public boolean repetido;
    }

    /** Respuesta de convertirMoneda: codigo 1 = exito, -1 = error; "conversion" solo viene si salio bien. */
    public static class ResultadoConversion {
        public int codigo;
        public String mensaje = "";
        public Conversion conversion;
    }

    /** Respuesta de pagarQr: codigo 1 = exito, -1 = error; "pago" solo viene si salio bien. */
    public static class ResultadoPago {
        public int codigo;
        public String mensaje = "";
        public Pago pago;
        private transient int http = 200;

        public static ResultadoPago exito(Pago pago) {
            ResultadoPago r = new ResultadoPago();
            r.codigo = 1;
            r.mensaje = pago.repetido ? "El pago ya estaba registrado; no se cobró de nuevo" : "Pago realizado";
            r.pago = pago;
            return r;
        }

        public static ResultadoPago error(int http, String mensaje) {
            ResultadoPago r = new ResultadoPago();
            r.codigo = -1;
            r.mensaje = mensaje;
            r.http = http;
            return r;
        }

        public int estadoHttp() {
            return http;
        }
    }
}

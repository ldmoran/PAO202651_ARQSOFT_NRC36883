package ec.edu.monster.aerolinea.modelos;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Objetos que viajan en los mensajes SOAP. */
public final class Modelos {
    private Modelos() {}

    @XmlAccessorType(XmlAccessType.FIELD)
    public static class Sesion {
        public String token, usuario, nombre, rol;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static class Ciudad {
        public String codigo, ciudad, aeropuerto, pais;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static class Vuelo {
        public int idVuelo, asientosLibres;
        public String numero, origen, destino, horaSalida, avion, matricula;
        public BigDecimal valor;
        public boolean mayorValor;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static class MapaAsientos {
        public int idVuelo, filas;
        public String columnas, avion;
        public int filasEjecutiva, filasPremium;
        public BigDecimal precioEjecutiva, precioPremium, precioEconomica;
        public List<String> ocupados = new ArrayList<>();
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static class BoletoPedido {
        public int idVuelo;
        public String asiento, pasajeroNombre, pasajeroCedula;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static class Pedido {
        public String clienteNombre, clienteCedula, clienteEmail, formaPago;
        public BigDecimal tasaMensual;
        public int cuotas;
        public List<BoletoPedido> boletos = new ArrayList<>();
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static class Boleto {
        public int idVuelo;
        public String numeroVuelo, origen, destino, horaSalida, avion, matricula, asiento, clase, pasajeroNombre, pasajeroCedula;
        public BigDecimal valor;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static class Cuota {
        public int numero;
        public String vencimiento;
        public BigDecimal valorCuota, interes, capital, saldo;
    }

    /** Factura de una compra: sirve tambien como comprobante y como resumen del historial. */
    @XmlAccessorType(XmlAccessType.FIELD)
    public static class Factura {
        public int idCompra, cantidad, numCuotas;
        public String numero, fecha, vendedor, clienteNombre, clienteCedula, clienteEmail, formaPago, estado, rutas;
        public BigDecimal subtotal, iva, total, tasaMensual;
        public List<Boleto> boletos = new ArrayList<>();
        public List<Cuota> cuotas = new ArrayList<>();
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static class Movimiento {
        public String fecha, usuario, tipo, cliente, detalle, formaPago;
        public BigDecimal monto;
        public Integer idCompra;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static class PagoQr {
        public String tokenPago, contenido, imagenBase64, estado;
        public BigDecimal total;
        public int idCompra;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static class PagoPendiente {
        public String tokenPago, cliente, detalle, fecha, imagenBase64;
        public BigDecimal total;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static class Conversion {
        public String moneda, fechaTasa;
        public BigDecimal montoUsd, tasa, montoConvertido;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static class Agencia {
        public String codigo, nombre, direccion, ciudad, telefono, horario;
        public BigDecimal latitud, longitud;
    }

    /** Respuesta de las consultas: cada operacion llena solo su lista. */
    @XmlAccessorType(XmlAccessType.FIELD)
    public static class Listado {
        public String mensaje;
        public List<Ciudad> ciudades;
        public List<Vuelo> vuelos;
        public List<Cuota> cuotas;
        public List<Factura> compras;
        public List<Movimiento> movimientos;
        public List<String> monedas;
        public List<Agencia> agencias;
        public List<PagoPendiente> pagos;
    }
}

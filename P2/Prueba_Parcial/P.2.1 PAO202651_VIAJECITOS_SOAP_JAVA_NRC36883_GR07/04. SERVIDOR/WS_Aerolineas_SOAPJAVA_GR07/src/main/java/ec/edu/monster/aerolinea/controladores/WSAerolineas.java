package ec.edu.monster.aerolinea.controladores;

import ec.edu.monster.aerolinea.modelos.Modelos.*;
import ec.edu.monster.aerolinea.servicios.*;
import jakarta.jws.WebMethod;
import jakarta.jws.WebParam;
import jakarta.jws.WebService;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Web Service SOAP de Aerolineas Condor, consumido por el sistema de Viajecitos SA. */
@WebService(serviceName = "WSAerolineas", targetNamespace = "http://ws.aerolineascondor.monster.edu.ec/")
public class WSAerolineas {
    private final ServicioSesion sesiones = new ServicioSesion();
    private final ServicioVentas ventas = new ServicioVentas();
    private final ServicioMashup mashup = new ServicioMashup();

    @WebMethod
    public Sesion iniciarSesion(@WebParam(name = "usuario") String usuario, @WebParam(name = "contrasena") String contrasena) {
        return sesiones.iniciar(usuario, contrasena);
    }

    @WebMethod
    public void cerrarSesion(@WebParam(name = "token") String token) {
        sesiones.cerrar(token);
    }

    @WebMethod
    public Listado listarCiudades() {
        return ventas.ciudades();
    }

    @WebMethod
    public Listado buscarVuelos(@WebParam(name = "origen") String origen, @WebParam(name = "destino") String destino,
                                @WebParam(name = "fecha") String fecha) {
        return ventas.buscarVuelos(origen, destino, fecha);
    }

    @WebMethod
    public MapaAsientos obtenerAsientos(@WebParam(name = "idVuelo") int idVuelo) {
        return ventas.asientos(idVuelo);
    }

    @WebMethod
    public Listado simularCredito(@WebParam(name = "monto") BigDecimal monto, @WebParam(name = "tasaMensual") BigDecimal tasaMensual,
                                  @WebParam(name = "cuotas") int cuotas) {
        Listado l = new Listado();
        l.cuotas = Reglas.amortizar(monto, tasaMensual, cuotas, LocalDate.now());
        return l;
    }

    @WebMethod
    public Factura comprarBoletos(@WebParam(name = "token") String token, @WebParam(name = "pedido") Pedido pedido) {
        return ventas.comprar(sesiones.exigir(token), pedido);
    }

    @WebMethod
    public Factura obtenerFactura(@WebParam(name = "token") String token, @WebParam(name = "idCompra") int idCompra) {
        return ventas.factura(sesiones.exigir(token), idCompra);
    }

    @WebMethod
    public Listado listarCompras(@WebParam(name = "token") String token, @WebParam(name = "filtro") String filtro) {
        return ventas.compras(sesiones.exigir(token), filtro);
    }

    @WebMethod
    public Factura anularCompra(@WebParam(name = "token") String token, @WebParam(name = "idCompra") int idCompra) {
        return ventas.anular(sesiones.exigir(token), idCompra);
    }

    @WebMethod
    public Listado listarMovimientos(@WebParam(name = "token") String token, @WebParam(name = "filtro") String filtro) {
        return ventas.movimientos(sesiones.exigir(token), filtro);
    }

    @WebMethod
    public PagoQr generarPagoQr(@WebParam(name = "token") String token, @WebParam(name = "pedido") Pedido pedido) {
        return mashup.generarQr(sesiones.exigir(token), pedido);
    }

    @WebMethod
    public Listado listarPagosPendientes(@WebParam(name = "token") String token) {
        return mashup.pendientes(sesiones.exigir(token));
    }

    @WebMethod
    public PagoQr consultarPagoQr(@WebParam(name = "token") String token, @WebParam(name = "tokenPago") String tokenPago) {
        return mashup.consultarQr(sesiones.exigir(token), tokenPago);
    }

    @WebMethod
    public Factura confirmarPagoQr(@WebParam(name = "token") String token, @WebParam(name = "tokenPago") String tokenPago) {
        return mashup.confirmarQr(sesiones.exigir(token), tokenPago);
    }

    @WebMethod
    public Listado listarMonedas() {
        return mashup.monedas();
    }

    @WebMethod
    public Conversion convertirDivisa(@WebParam(name = "monto") BigDecimal monto, @WebParam(name = "moneda") String moneda) {
        return mashup.convertir(monto, moneda);
    }

    @WebMethod
    public Listado listarAgencias() {
        return mashup.agencias();
    }
}

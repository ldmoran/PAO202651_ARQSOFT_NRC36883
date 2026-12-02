package ec.edu.monster.eureka.ws;

import ec.edu.monster.eureka.db.ConexionMySql;
import ec.edu.monster.eureka.integracion.FrankfurterClient;
import ec.edu.monster.eureka.integracion.ProveedorTasas.TasaNoDisponibleException;
import ec.edu.monster.eureka.integracion.QrGenerador;
import ec.edu.monster.eureka.modelos.DatosCuenta;
import ec.edu.monster.eureka.modelos.Mashup;
import ec.edu.monster.eureka.modelos.MovimientoData;
import ec.edu.monster.eureka.modelos.ResultadoOperacion;
import ec.edu.monster.eureka.repositorios.EurekaRepositorio;
import ec.edu.monster.eureka.repositorios.MashupRepositorio;
import ec.edu.monster.eureka.servicios.ServicioEureka;
import ec.edu.monster.eureka.servicios.ServicioMashup;
import jakarta.jws.WebMethod;
import jakarta.jws.WebParam;
import jakarta.jws.WebResult;
import jakarta.jws.WebService;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Servicio SOAP de EurekaBank. Solo delega en ServicioEureka (que usa MySQL) y, para el mashup (conversion de moneda,
 * pagos con QR y agencias), en ServicioMashup.
 */
@WebService(serviceName = "WSEurekaBank", targetNamespace = "http://ws.eurekabank.monster.edu.ec/")
public class WSEurekaBank {

    private final ServicioEureka servicio;
    private final ServicioMashup mashup;

    /** Constructor que usa el servidor de aplicaciones (MySQL y Frankfurter). */
    public WSEurekaBank() {
        this(new ServicioEureka(new EurekaRepositorio(new ConexionMySql())),
                new ServicioMashup(new MashupRepositorio(new ConexionMySql()), new FrankfurterClient()));
    }

    /** Constructor para pruebas: permite inyectar otro servicio. */
    public WSEurekaBank(ServicioEureka servicio) {
        this(servicio, null);
    }

    public WSEurekaBank(ServicioEureka servicio, ServicioMashup mashup) {
        this.servicio = servicio;
        this.mashup = mashup;
    }

    @WebMethod(operationName = "traerMovimientos")
    @WebResult(name = "MovimientoData")
    public List<MovimientoData> traerMovimientos(@WebParam(name = "cuenta") String cuenta) {
        try {
            return servicio.movimientos(cuenta);
        } catch (RuntimeException e) {
            return new ArrayList<>();
        }
    }

    @WebMethod(operationName = "regMovimiento")
    @WebResult(name = "resultado")
    public ResultadoOperacion regMovimiento(@WebParam(name = "cuentaOrigen") String cuentaOrigen,
            @WebParam(name = "cuentaDestino") String cuentaDestino, @WebParam(name = "tipo") String tipo,
            @WebParam(name = "importe") double importe) {
        return servicio.registrar(cuentaOrigen, cuentaDestino, tipo, importe);
    }

    @WebMethod(operationName = "iniciarSesion")
    @WebResult(name = "resultado")
    public boolean iniciarSesion(@WebParam(name = "usuario") String usuario,
            @WebParam(name = "contrasena") String contrasena) {
        try {
            return servicio.iniciarSesion(usuario, contrasena);
        } catch (RuntimeException e) {
            return false;
        }
    }

    @WebMethod(operationName = "traerCuentasConClientes")
    @WebResult(name = "GetDatosCuentasResult")
    public List<DatosCuenta> traerCuentasConClientes() {
        try {
            return servicio.cuentas();
        } catch (RuntimeException e) {
            return new ArrayList<>();
        }
    }

    @WebMethod(operationName = "tipoMovimientosPermitidos")
    @WebResult(name = "tipoMovimiento")
    public List<String> tipoMovimientosPermitidos() {
        return new ArrayList<>(servicio.tiposPermitidos());
    }

    // ------------------------------------------------------------------ mashup
    @WebMethod(operationName = "monedasConversion")
    @WebResult(name = "moneda")
    public List<Mashup.Moneda> monedasConversion() {
        return new ArrayList<>(ServicioMashup.MONEDAS);
    }

    /** Convierte un monto con la tasa de Frankfurter. codigo 1 = exito, -1 = error (ver mensaje). */
    @WebMethod(operationName = "convertirMoneda")
    @WebResult(name = "resultado")
    public Mashup.ResultadoConversion convertirMoneda(@WebParam(name = "de") String de, @WebParam(name = "a") String a,
            @WebParam(name = "monto") double monto) {
        Mashup.ResultadoConversion r = new Mashup.ResultadoConversion();
        try {
            if (Double.isNaN(monto) || Double.isInfinite(monto)) {
                throw new EurekaRepositorio.ReglaNegocio("El monto debe ser un número");
            }
            r.conversion = mashup.convertir(de, a, BigDecimal.valueOf(monto));
            r.codigo = 1;
            r.mensaje = "Conversión realizada";
        } catch (EurekaRepositorio.ReglaNegocio | TasaNoDisponibleException e) {
            r.codigo = -1;
            r.mensaje = e.getMessage();
        } catch (RuntimeException e) {
            r.codigo = -1;
            r.mensaje = "Error interno del servidor";
        }
        return r;
    }

    @WebMethod(operationName = "traerAgencias")
    @WebResult(name = "agencia")
    public List<Mashup.Agencia> traerAgencias() {
        try {
            return mashup.agencias();
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    @WebMethod(operationName = "traerEstablecimientos")
    @WebResult(name = "establecimiento")
    public List<Mashup.Establecimiento> traerEstablecimientos() {
        try {
            return mashup.establecimientos();
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    /** Devuelve el establecimiento dueno del QR (acepta el token o el texto completo EUREKABANK|PAY|token); nada si no es valido. */
    @WebMethod(operationName = "identificarQr")
    @WebResult(name = "establecimiento")
    public Mashup.Establecimiento identificarQr(@WebParam(name = "codigo") String codigo) {
        try {
            String token = QrGenerador.extraerToken(codigo);
            return mashup.identificar(token != null ? token : codigo);
        } catch (Exception e) {
            return null;
        }
    }

    /** Imagen PNG del QR del establecimiento (arreglo vacio si el codigo no es valido). */
    @WebMethod(operationName = "imagenQr")
    @WebResult(name = "png")
    public byte[] imagenQr(@WebParam(name = "codigo") String codigo) {
        try {
            String t = QrGenerador.extraerToken(codigo);
            String limpio = t != null ? t : codigo;
            return mashup.identificar(limpio) == null ? new byte[0] : QrGenerador.png(QrGenerador.contenidoPara(limpio.toLowerCase()), 320);
        } catch (Exception e) {
            return new byte[0];
        }
    }

    /** Paga un QR. "monto" es lo que recibe el comercio; la misma claveIdempotencia no cobra dos veces. */
    @WebMethod(operationName = "pagarQr")
    @WebResult(name = "resultado")
    public Mashup.ResultadoPago pagarQr(@WebParam(name = "codigo") String codigo, @WebParam(name = "cuentaOrigen") String cuentaOrigen,
            @WebParam(name = "monto") double monto, @WebParam(name = "claveIdempotencia") String claveIdempotencia) {
        if (Double.isNaN(monto) || Double.isInfinite(monto)) {
            return Mashup.ResultadoPago.error(400, "El monto debe ser un número");
        }
        String token = QrGenerador.extraerToken(codigo);
        return mashup.pagar(token != null ? token : codigo, cuentaOrigen, BigDecimal.valueOf(monto), claveIdempotencia);
    }

    @WebMethod(operationName = "historialPagosQr")
    @WebResult(name = "pago")
    public List<Mashup.Pago> historialPagosQr(@WebParam(name = "cuenta") String cuenta) {
        try {
            return mashup.historial(cuenta);
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }
}

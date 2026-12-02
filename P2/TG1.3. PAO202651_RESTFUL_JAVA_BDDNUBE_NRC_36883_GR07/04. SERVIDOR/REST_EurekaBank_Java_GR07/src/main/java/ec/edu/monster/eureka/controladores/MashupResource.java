package ec.edu.monster.eureka.controladores;

import ec.edu.monster.eureka.datos.Datos;
import ec.edu.monster.eureka.datos.MashupRepositorio;
import ec.edu.monster.eureka.integracion.ProveedorTasas.TasaNoDisponibleException;
import ec.edu.monster.eureka.integracion.QrGenerador;
import ec.edu.monster.eureka.modelos.Mashup.Establecimiento;
import ec.edu.monster.eureka.modelos.Mashup.ResultadoPago;
import ec.edu.monster.eureka.modelos.ReglaNegocio;
import ec.edu.monster.eureka.modelos.ResultadoOperacion;
import ec.edu.monster.eureka.servicios.ServicioMashup;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.math.BigDecimal;

/**
 * Mashup de EurekaBank (se agrega a la API existente, no cambia nada de lo anterior):
 * GET conversion, GET conversion/monedas, GET agencias, GET establecimientos, GET qr/{token}, GET qr/{token}/png,
 * POST pagos-qr y GET pagos-qr.
 */
@Path("/")
@Produces(MediaType.APPLICATION_JSON)
public class MashupResource {

    private static ServicioMashup servicio() {
        return new ServicioMashup(new MashupRepositorio(Datos.fuente()), Datos.tasas());
    }

    private static Response interno() {
        return Response.status(500).entity(ResultadoOperacion.errorInterno()).build();
    }

    @GET
    @Path("conversion/monedas")
    public Response monedas() {
        return Response.ok(ServicioMashup.MONEDAS).build();
    }

    @GET
    @Path("conversion")
    public Response convertir(@QueryParam("de") String de, @QueryParam("a") String a, @QueryParam("monto") String monto) {
        BigDecimal valor;
        try {
            valor = new BigDecimal(monto == null ? "" : monto.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            return Response.status(400).entity(ResultadoOperacion.invalido("El monto debe ser un número")).build();
        }
        try {
            return Response.ok(servicio().convertir(de, a, valor)).build();
        } catch (ReglaNegocio e) {
            return Response.status(422).entity(ResultadoOperacion.regla(e.getMessage())).build();
        } catch (TasaNoDisponibleException e) {
            return Response.status(503).entity(ResultadoOperacion.regla(e.getMessage())).build();
        } catch (RuntimeException e) {
            return interno();
        }
    }

    @GET
    @Path("agencias")
    public Response agencias() {
        try {
            return Response.ok(servicio().agencias()).build();
        } catch (Exception e) {
            return interno();
        }
    }

    @GET
    @Path("establecimientos")
    public Response establecimientos() {
        try {
            return Response.ok(servicio().establecimientos()).build();
        } catch (Exception e) {
            return interno();
        }
    }

    @GET
    @Path("qr/{token}")
    public Response identificar(@PathParam("token") String token) {
        try {
            Establecimiento e = servicio().identificar(token);
            return e == null
                    ? Response.status(404).entity(ResultadoOperacion.regla("El código QR no es válido o ya no está vigente")).build()
                    : Response.ok(e).build();
        } catch (Exception e) {
            return interno();
        }
    }

    /** Imagen PNG del QR de un establecimiento (contenido EUREKABANK|PAY|token). */
    @GET
    @Path("qr/{token}/png")
    @Produces("image/png")
    public Response png(@PathParam("token") String token) {
        try {
            if (servicio().identificar(token) == null) {
                return Response.status(404).type(MediaType.APPLICATION_JSON).entity(ResultadoOperacion.regla("El código QR no es válido o ya no está vigente")).build();
            }
            return Response.ok(QrGenerador.png(QrGenerador.contenidoPara(token.toLowerCase()), 320)).header("Cache-Control", "no-store").build();
        } catch (Exception e) {
            return interno();
        }
    }

    @POST
    @Path("pagos-qr")
    @Consumes(MediaType.APPLICATION_JSON)
    public Response pagar(SolicitudPagoQr s) {
        if (s == null) {
            return Response.status(400).entity(ResultadoOperacion.invalido("La solicitud es obligatoria")).build();
        }
        // El QR puede llegar tal como lo lee la camara (EUREKABANK|PAY|token) o solo el token.
        String token = QrGenerador.extraerToken(s.getToken());
        ResultadoPago r = servicio().pagar(token != null ? token : s.getToken(), s.getCuentaOrigen(), s.getMonto(), s.getClaveIdempotencia());
        return Response.status(r.estadoHttp()).entity(r).build();
    }

    @GET
    @Path("pagos-qr")
    public Response historial(@QueryParam("cuenta") String cuenta) {
        try {
            return Response.ok(servicio().historial(cuenta)).build();
        } catch (Exception e) {
            return interno();
        }
    }
}

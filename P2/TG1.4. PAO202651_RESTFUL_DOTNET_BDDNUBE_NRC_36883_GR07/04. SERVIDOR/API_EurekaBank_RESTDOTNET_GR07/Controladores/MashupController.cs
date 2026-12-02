using ec.edu.monster.eureka.Datos;
using ec.edu.monster.eureka.Integracion;
using ec.edu.monster.eureka.Modelos;
using ec.edu.monster.eureka.Servicios;
using Microsoft.AspNetCore.Mvc;

namespace ec.edu.monster.eureka.Controladores
{
    /// <summary>
    /// Mashup de EurekaBank (se agrega a la API existente, no cambia nada de lo anterior): conversion de moneda con Frankfurter,
    /// pagos con codigo QR y agencias en mapa.
    /// </summary>
    [ApiController]
    [Route("api")]
    public class MashupController : ControllerBase
    {
        /// <summary>Las pruebas cambian el proveedor de tasas por uno fijo (sin internet).</summary>
        public static IProveedorTasas Tasas { get; set; } = new FrankfurterClient();

        private static ServicioMashup Servicio() => new(new MashupRepositorio(BaseDatos.Fuente), Tasas);

        private ObjectResult Interno() => StatusCode(500, ResultadoOperacion.Error("Error interno del servidor"));

        [HttpGet("conversion/monedas")]
        public ActionResult<IReadOnlyList<Moneda>> MonedasPermitidas() => Ok(ServicioMashup.Monedas);

        [HttpGet("conversion")]
        public IActionResult Convertir([FromQuery] string? de, [FromQuery] string? a, [FromQuery] string? monto)
        {
            if (!decimal.TryParse((monto ?? "").Trim().Replace(',', '.'), System.Globalization.NumberStyles.Number,
                    System.Globalization.CultureInfo.InvariantCulture, out var valor))
                return BadRequest(ResultadoOperacion.Error("El monto debe ser un número"));
            try
            {
                return Ok(Servicio().Convertir(de, a, valor));
            }
            catch (ReglaNegocio e)
            {
                return UnprocessableEntity(ResultadoOperacion.Error(e.Message));
            }
            catch (TasaNoDisponibleException e)
            {
                return StatusCode(503, ResultadoOperacion.Error(e.Message));
            }
            catch (Exception)
            {
                return Interno();
            }
        }

        [HttpGet("agencias")]
        public IActionResult Agencias()
        {
            try { return Ok(Servicio().Agencias()); } catch (Exception) { return Interno(); }
        }

        [HttpGet("establecimientos")]
        public IActionResult Establecimientos()
        {
            try { return Ok(Servicio().Establecimientos()); } catch (Exception) { return Interno(); }
        }

        [HttpGet("qr/{token}")]
        public IActionResult Identificar(string token)
        {
            try
            {
                var e = Servicio().Identificar(token);
                return e is null ? NotFound(ResultadoOperacion.Error("El código QR no es válido o ya no está vigente")) : Ok(e);
            }
            catch (Exception) { return Interno(); }
        }

        /// <summary>Imagen PNG del QR de un establecimiento (contenido EUREKABANK|PAY|token).</summary>
        [HttpGet("qr/{token}/png")]
        public IActionResult Png(string token)
        {
            try
            {
                if (Servicio().Identificar(token) is null) return NotFound(ResultadoOperacion.Error("El código QR no es válido o ya no está vigente"));
                Response.Headers.CacheControl = "no-store";
                return File(QrGenerador.Png(QrGenerador.ContenidoPara(token.ToLowerInvariant())), "image/png");
            }
            catch (Exception) { return Interno(); }
        }

        [HttpPost("pagos-qr")]
        public IActionResult Pagar([FromBody] PagoQrRequest? s)
        {
            if (s is null) return BadRequest(ResultadoOperacion.Error("La solicitud es obligatoria"));
            // El QR puede llegar tal como lo lee la camara (EUREKABANK|PAY|token) o solo el token.
            var token = QrGenerador.ExtraerToken(s.Token) ?? s.Token;
            var r = Servicio().Pagar(token, s.CuentaOrigen, s.Monto, s.ClaveIdempotencia);
            return StatusCode(r.EstadoHttp, r);
        }

        [HttpGet("pagos-qr")]
        public IActionResult Historial([FromQuery] string? cuenta)
        {
            try { return Ok(Servicio().Historial(cuenta)); } catch (Exception) { return Interno(); }
        }
    }
}

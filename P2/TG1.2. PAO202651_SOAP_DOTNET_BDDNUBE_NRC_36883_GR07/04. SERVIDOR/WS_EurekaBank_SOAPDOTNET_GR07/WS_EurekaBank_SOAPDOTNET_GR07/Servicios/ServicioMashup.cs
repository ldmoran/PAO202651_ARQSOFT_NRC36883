using System.Text.RegularExpressions;
using ec.edu.monster.eureka.Datos;
using ec.edu.monster.eureka.Integracion;
using ec.edu.monster.eureka.Modelos;

namespace ec.edu.monster.eureka.Servicios
{
    /// <summary>Reglas del mashup: conversion de moneda (Frankfurter), pago con QR y consulta de agencias.</summary>
    public class ServicioMashup
    {
        /// <summary>Monedas que ofrece la pantalla de conversion (las de las cuentas mas las de uso comun).</summary>
        public static readonly IReadOnlyList<Moneda> Monedas = new List<Moneda>
        {
            new() { Codigo = "USD", Nombre = "Dólar estadounidense" }, new() { Codigo = "PEN", Nombre = "Sol peruano" },
            new() { Codigo = "EUR", Nombre = "Euro" }, new() { Codigo = "GBP", Nombre = "Libra esterlina" },
            new() { Codigo = "COP", Nombre = "Peso colombiano" }, new() { Codigo = "MXN", Nombre = "Peso mexicano" },
            new() { Codigo = "CAD", Nombre = "Dólar canadiense" }, new() { Codigo = "CHF", Nombre = "Franco suizo" },
            new() { Codigo = "JPY", Nombre = "Yen japonés" }, new() { Codigo = "BRL", Nombre = "Real brasileño" },
            new() { Codigo = "CLP", Nombre = "Peso chileno" }, new() { Codigo = "ARS", Nombre = "Peso argentino" }
        };

        private const decimal Maximo = 1_000_000m;
        private static readonly Regex Clave = new("^[A-Za-z0-9_-]{8,64}$");

        private readonly MashupRepositorio repo;
        private readonly IProveedorTasas tasas;
        private readonly string empleado;

        public ServicioMashup(MashupRepositorio repo, IProveedorTasas tasas, string empleado = ServicioEureka.EmpleadoPorDefecto)
        {
            this.repo = repo;
            this.tasas = tasas;
            this.empleado = empleado;
        }

        /// <summary>Convierte un monto. Lanza ReglaNegocio si los datos no sirven o TasaNoDisponibleException si no hay tasa.</summary>
        public Conversion Convertir(string? de, string? a, decimal monto)
        {
            var origen = MonedaValida(de);
            var destino = MonedaValida(a);
            if (monto <= 0 || monto > Maximo) throw new ReglaNegocio("El monto debe ser mayor a 0 y no superar 1 000 000.");
            var t = tasas.Obtener(origen, destino);
            var m = Math.Round(monto, 2, MidpointRounding.AwayFromZero);
            return new Conversion
            {
                De = origen,
                A = destino,
                Monto = m,
                Tasa = t.Valor,
                Resultado = Math.Round(m * t.Valor, 2, MidpointRounding.AwayFromZero),
                Fecha = t.Fecha,
                Obsoleta = t.Obsoleta
            };
        }

        public List<Agencia> Agencias() => repo.Agencias();

        public List<Establecimiento> Establecimientos() => repo.Establecimientos(null);

        /// <summary>Establecimiento dueno de un QR vigente, o null si el QR no existe o fue anulado.</summary>
        public Establecimiento? Identificar(string? token)
        {
            if (!QrGenerador.EsToken(token)) return null;
            return repo.Establecimientos(token!.ToLowerInvariant()).FirstOrDefault();
        }

        public List<Pago> Historial(string? cuenta) => repo.Historial(cuenta);

        /// <summary>
        /// Paga un QR. "monto" es lo que recibe el establecimiento (en la moneda de su cuenta); si la cuenta del cliente esta en otra
        /// moneda se debita el equivalente segun la tasa del momento. Reintentar con la misma clave no cobra dos veces.
        /// </summary>
        public ResultadoPago Pagar(string? token, string? cuentaOrigen, decimal? monto, string? clave)
        {
            if (string.IsNullOrWhiteSpace(cuentaOrigen)) return ResultadoPago.Error(400, "Cuenta origen es requerida");
            if (monto is null || monto <= 0 || monto > Maximo) return ResultadoPago.Error(400, "El monto debe ser mayor a 0 y no superar 1 000 000");
            if (clave is null || !Clave.IsMatch(clave))
                return ResultadoPago.Error(400, "La clave de idempotencia es obligatoria (8 a 64 letras, números, guion o guion bajo)");
            var importeDestino = Math.Round(monto.Value, 2, MidpointRounding.AwayFromZero);
            if (importeDestino <= 0) return ResultadoPago.Error(400, "El monto debe ser mayor a 0");
            var origen = cuentaOrigen.Trim();
            try
            {
                var previo = repo.PagoPorClave(clave);
                if (previo is not null && previo.CuentaOrigen == origen && previo.ImporteDestino == importeDestino)
                {
                    previo.Repetido = true;
                    return ResultadoPago.Exito(previo);
                }
                var est = Identificar(token);
                if (est is null) return ResultadoPago.Error(422, "El código QR no es válido o ya no está vigente");
                var monedaOrigen = repo.MonedaDeCuenta(origen);
                if (monedaOrigen is null) return ResultadoPago.Error(422, $"La cuenta {origen} no existe o no esta activa.");
                var tasa = 1m;
                var importeOrigen = importeDestino;
                if (monedaOrigen != est.Moneda)
                {
                    // valor = unidades de la moneda del establecimiento por 1 de la moneda del cliente
                    tasa = tasas.Obtener(monedaOrigen, est.Moneda).Valor;
                    importeOrigen = Math.Round(importeDestino / tasa, 2, MidpointRounding.AwayFromZero);
                    if (importeOrigen <= 0) importeOrigen = 0.01m;
                }
                return ResultadoPago.Exito(repo.Pagar(est, origen, importeOrigen, monedaOrigen, importeDestino, tasa, clave, empleado));
            }
            catch (ReglaNegocio e)
            {
                return ResultadoPago.Error(422, e.Message);
            }
            catch (TasaNoDisponibleException e)
            {
                return ResultadoPago.Error(503, e.Message);
            }
            catch (Exception)
            {
                return ResultadoPago.Error(500, "Error interno del servidor");
            }
        }

        private static string MonedaValida(string? codigo)
        {
            var c = (codigo ?? "").Trim().ToUpperInvariant();
            if (Monedas.Any(m => m.Codigo == c)) return c;
            throw new ReglaNegocio("Moneda no permitida: " + codigo);
        }
    }
}

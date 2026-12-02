using System.Collections.Concurrent;
using System.Globalization;
using System.Text.Json;
using System.Text.RegularExpressions;
using QRCoder;

namespace ec.edu.monster.eureka.Integracion
{
    /// <summary>Tasa de cambio: cuantas unidades de "A" valen 1 unidad de "De".</summary>
    public record Tasa(string De, string A, decimal Valor, string? Fecha, bool Obsoleta);

    /// <summary>No hay forma de obtener la tasa (sin red y sin copia reciente).</summary>
    public class TasaNoDisponibleException : Exception
    {
        public TasaNoDisponibleException(string mensaje) : base(mensaje) { }
    }

    /// <summary>Origen de los tipos de cambio. En produccion es Frankfurter; las pruebas usan uno fijo.</summary>
    public interface IProveedorTasas
    {
        Tasa Obtener(string de, string a);
    }

    /// <summary>
    /// Cliente de Frankfurter (https://frankfurter.dev, tipos de cambio publicos y sin llave). Guarda cada tasa 15 minutos;
    /// si el servicio falla reintenta y, como ultimo recurso, usa la ultima tasa guardada si tiene menos de 24 horas
    /// (la respuesta se marca como obsoleta).
    /// </summary>
    public class FrankfurterClient : IProveedorTasas
    {
        private static readonly TimeSpan Vigencia = TimeSpan.FromMinutes(15);
        private static readonly TimeSpan MaximaEdad = TimeSpan.FromHours(24);
        private static readonly Regex Iso = new("^[A-Z]{3}$");

        private record Guardada(Tasa Tasa, DateTime Momento);

        private readonly ConcurrentDictionary<string, Guardada> cache = new();
        private readonly HttpClient http;
        private readonly string baseUrl;

        public FrankfurterClient(string baseUrl = "https://api.frankfurter.dev/v2/rate/", HttpMessageHandler? manejador = null)
        {
            this.baseUrl = baseUrl.EndsWith('/') ? baseUrl : baseUrl + "/";
            http = manejador is null ? new HttpClient() : new HttpClient(manejador);
            http.Timeout = TimeSpan.FromSeconds(6);
        }

        public Tasa Obtener(string de, string a)
        {
            if (!Iso.IsMatch(de) || !Iso.IsMatch(a)) throw new ArgumentException("Codigo de moneda no valido");
            if (de == a) return new Tasa(de, a, 1m, null, false);
            var clave = de + a;
            var ahora = DateTime.UtcNow;
            cache.TryGetValue(clave, out var g);
            if (g is not null && ahora - g.Momento < Vigencia) return g.Tasa;
            for (var intento = 0; intento < 2; intento++)
            {
                try
                {
                    var nueva = Consultar(de, a);
                    cache[clave] = new Guardada(nueva, ahora);
                    return nueva;
                }
                catch (Exception e) when (e is HttpRequestException or TaskCanceledException or JsonException or InvalidDataException or FormatException)
                {
                    // se reintenta una vez y luego se usa la copia guardada
                }
            }
            if (g is not null && ahora - g.Momento < MaximaEdad) return g.Tasa with { Obsoleta = true };
            throw new TasaNoDisponibleException("El servicio de tipos de cambio no responde. Intente de nuevo en unos minutos.");
        }

        private Tasa Consultar(string de, string a)
        {
            using var resp = http.GetAsync(baseUrl + de.ToLowerInvariant() + "/" + a.ToLowerInvariant()).GetAwaiter().GetResult();
            if (!resp.IsSuccessStatusCode) throw new HttpRequestException("Frankfurter respondio " + (int)resp.StatusCode);
            using var doc = JsonDocument.Parse(resp.Content.ReadAsStringAsync().GetAwaiter().GetResult());
            if (!doc.RootElement.TryGetProperty("rate", out var rate)) throw new InvalidDataException("Respuesta sin tasa");
            var valor = rate.GetDecimal();
            if (valor <= 0) throw new InvalidDataException("Tasa no valida");
            var fecha = doc.RootElement.TryGetProperty("date", out var f) ? f.GetString() : null;
            return new Tasa(de, a, valor, fecha, false);
        }
    }

    /// <summary>Formato del contenido del QR (EUREKABANK|PAY|token) y generacion de su imagen PNG.</summary>
    public static class QrGenerador
    {
        public const string Prefijo = "EUREKABANK|PAY|";
        private const string PatronToken = "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}";
        private static readonly Regex SoloToken = new("^" + PatronToken + "$");
        private static readonly Regex Contenido = new(@"^EUREKABANK\|PAY\|(" + PatronToken + ")$");

        public static bool EsToken(string? texto) => texto is not null && SoloToken.IsMatch(texto);

        public static string ContenidoPara(string token) => Prefijo + token;

        /// <summary>Devuelve el token si el texto leido del QR tiene el formato de EurekaBank; si no, null.</summary>
        public static string? ExtraerToken(string? contenido)
        {
            if (contenido is null) return null;
            var m = Contenido.Match(contenido.Trim());
            return m.Success ? m.Groups[1].Value.ToLowerInvariant() : null;
        }

        public static byte[] Png(string contenido)
        {
            using var generador = new QRCodeGenerator();
            using var datos = generador.CreateQrCode(contenido, QRCodeGenerator.ECCLevel.M);
            return new PngByteQRCode(datos).GetGraphic(8);
        }
    }
}

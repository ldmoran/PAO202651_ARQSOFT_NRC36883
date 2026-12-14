using System.Globalization;
using System.Text;
using System.Text.Json;
using System.Text.Json.Nodes;
using System.Text.RegularExpressions;
using System.Xml.Linq;

namespace ec.edu.monster.Cliente.Servicios
{
    /// <summary>
    /// Traduce las llamadas del mashup que hace el navegador (rutas tipo REST: conversion, agencias, qr, pagos-qr...) a operaciones
    /// SOAP de EurekaBank y devuelve la respuesta en JSON. Asi la misma interfaz (js/mashup.js) sirve con cualquier servidor
    /// SOAP (Java o .NET): los dos publican el mismo contrato.
    /// </summary>
    public static class MashupApi
    {
        public record Respuesta(int Estado, string Tipo, byte[] Cuerpo);

        private const string Json = "application/json";
        private static readonly Regex Token = new("^[0-9a-fA-F-]{36}$");
        private static readonly HashSet<string> Numeros = new() { "latitud", "longitud", "tasa", "monto", "resultado", "importeOrigen", "importeDestino", "id" };
        private static readonly HashSet<string> Booleanos = new() { "obsoleta", "repetido" };

        /// <summary>Atiende una llamada. "ruta" puede traer la cadena de consulta (conversion?de=USD&amp;a=PEN&amp;monto=10).</summary>
        public static async Task<Respuesta> Atender(SesionCliente sesion, string metodo, string ruta, string? cuerpo)
        {
            var corte = ruta.IndexOf('?');
            var camino = corte < 0 ? ruta : ruta[..corte];
            var p = System.Web.HttpUtility.ParseQueryString(corte < 0 ? "" : ruta[(corte + 1)..]);
            string Q(string n) => p[n] ?? "";

            switch (camino)
            {
                case "cuentas": return await Cuentas(sesion);
                case "conversion/monedas": return await Lista(sesion, "monedasConversion", "moneda");
                case "conversion": return await Convertir(sesion, Q("de"), Q("a"), Q("monto"));
                case "agencias": return await Lista(sesion, "traerAgencias", "agencia");
                case "establecimientos": return await Lista(sesion, "traerEstablecimientos", "establecimiento");
                case "pagos-qr":
                    return metodo == "POST" ? await Pagar(sesion, cuerpo) : await Lista(sesion, "historialPagosQr", "pago", ("cuenta", Q("cuenta")));
            }
            if (camino.StartsWith("qr/") && camino.Split('/') is { Length: 2 or 3 } partes && Token.IsMatch(partes[1]))
                return partes.Length == 3 ? (partes[2] == "png" ? await Png(sesion, partes[1]) : Error(404, "Recurso no encontrado")) : await Identificar(sesion, partes[1]);
            return Error(404, "Recurso no encontrado");
        }

        // ------------------------------------------------------------------ operaciones
        private static async Task<Respuesta> Cuentas(SesionCliente sesion)
        {
            var r = await sesion.Cuentas();
            if (!r.Ok) return Error(502, r.Error ?? "Error del servidor");
            var a = new JsonArray();
            foreach (var c in r.Datos!)
            {
                a.Add(new JsonObject
                {
                    ["codigo"] = c.Codigo, ["nombreCliente"] = c.NombreCliente, ["saldo"] = c.Saldo, ["estado"] = c.Estado,
                    ["moneda"] = c.Moneda, ["emailCliente"] = c.Email, ["telefonoCliente"] = c.Telefono
                });
            }
            return Salida(200, a);
        }

        private static async Task<Respuesta> Convertir(SesionCliente sesion, string de, string a, string monto)
        {
            if (!decimal.TryParse(monto.Replace(',', '.'), NumberStyles.Number, CultureInfo.InvariantCulture, out var valor))
                return Error(400, "El monto debe ser un número");
            var (doc, error) = await sesion.Operacion("convertirMoneda", ("de", de), ("a", a), ("monto", valor.ToString(CultureInfo.InvariantCulture)));
            if (Falla(error, out var mala)) return mala;
            var r = Primero(doc!, "resultado");
            if (r is null) return Error(502, "Respuesta inesperada del servicio");
            if (Hijo(r, "codigo") != "1") return Error(422, Hijo(r, "mensaje"));
            var c = Primero(r, "conversion");
            return c is null ? Error(502, "Respuesta inesperada del servicio") : Salida(200, Registro(c));
        }

        private static async Task<Respuesta> Identificar(SesionCliente sesion, string token)
        {
            var (doc, error) = await sesion.Operacion("identificarQr", ("codigo", token));
            if (Falla(error, out var mala)) return mala;
            var e = Primero(doc!, "establecimiento");
            return e is null || Hijo(e, "token").Length == 0 ? Error(404, "El código QR no es válido o ya no está vigente") : Salida(200, Registro(e));
        }

        private static async Task<Respuesta> Png(SesionCliente sesion, string token)
        {
            var (doc, error) = await sesion.Operacion("imagenQr", ("codigo", token));
            if (Falla(error, out var mala)) return mala;
            var b64 = doc!.Descendants().FirstOrDefault(e => e.Name.LocalName == "png")?.Value.Trim();
            return string.IsNullOrEmpty(b64) ? Error(404, "El código QR no es válido o ya no está vigente") : new Respuesta(200, "image/png", Convert.FromBase64String(b64));
        }

        private static async Task<Respuesta> Pagar(SesionCliente sesion, string? cuerpo)
        {
            JsonObject? o;
            try { o = JsonNode.Parse(string.IsNullOrWhiteSpace(cuerpo) ? "{}" : cuerpo) as JsonObject; }
            catch (JsonException) { o = null; }
            if (o is null) return Error(400, "El cuerpo de la solicitud no es un JSON válido");
            decimal monto;
            try
            {
                if (o["monto"] is not JsonValue mv || mv.GetValueKind() != JsonValueKind.Number) return Error(400, "El monto debe ser un número");
                monto = mv.GetValue<decimal>();
            }
            catch (Exception) { return Error(400, "El monto debe ser un número"); }
            var (doc, error) = await sesion.Operacion("pagarQr", ("codigo", Texto(o, "token")), ("cuentaOrigen", Texto(o, "cuentaOrigen")),
                ("monto", monto.ToString(CultureInfo.InvariantCulture)), ("claveIdempotencia", Texto(o, "claveIdempotencia")));
            if (Falla(error, out var mala)) return mala;
            var r = Primero(doc!, "resultado");
            if (r is null) return Error(502, "Respuesta inesperada del servicio");
            var codigo = int.TryParse(Hijo(r, "codigo"), out var c) ? c : -1;
            var salida = new JsonObject { ["codigo"] = codigo, ["mensaje"] = Hijo(r, "mensaje") };
            var pago = Primero(r, "pago");
            if (pago is not null) salida["pago"] = Registro(pago);
            return Salida(codigo == 1 ? 200 : 422, salida);
        }

        private static async Task<Respuesta> Lista(SesionCliente sesion, string operacion, string etiqueta, params (string, string?)[] parametros)
        {
            var (doc, error) = await sesion.Operacion(operacion, parametros);
            if (Falla(error, out var mala)) return mala;
            var a = new JsonArray();
            foreach (var e in Descendientes(doc!.Root!, etiqueta)) a.Add(Registro(e));
            return Salida(200, a);
        }

        // ------------------------------------------------------------------ XML a JSON
        /// <summary>Cada hijo simple del elemento pasa a ser un campo; los de Numeros y Booleanos salen como numero o booleano.</summary>
        private static JsonObject Registro(XElement e)
        {
            var o = new JsonObject();
            foreach (var h in e.Elements().Where(h => !h.HasElements))
            {
                var nombre = h.Name.LocalName;
                var valor = h.Value.Trim();
                if (Numeros.Contains(nombre) && valor.Length > 0 && decimal.TryParse(valor, NumberStyles.Number, CultureInfo.InvariantCulture, out var n))
                    o[nombre] = n;
                else if (Booleanos.Contains(nombre))
                    o[nombre] = string.Equals(valor, "true", StringComparison.OrdinalIgnoreCase);
                else
                    o[nombre] = valor;
            }
            return o;
        }

        private static XElement? Primero(XContainer raiz, string nombre) => Descendientes(raiz, nombre).FirstOrDefault();

        private static IEnumerable<XElement> Descendientes(XContainer raiz, string nombre) =>
            raiz.Descendants().Where(e => e.Name.LocalName == nombre);

        private static string Hijo(XElement padre, string nombre) =>
            padre.Elements().FirstOrDefault(h => h.Name.LocalName == nombre)?.Value.Trim() ?? "";

        private static string Texto(JsonObject o, string campo) =>
            o[campo] is JsonValue v && v.GetValueKind() == JsonValueKind.String ? v.GetValue<string>() : "";

        // ------------------------------------------------------------------ salida
        private static bool Falla(string? error, out Respuesta mala)
        {
            if (error is null) { mala = null!; return false; }
            mala = error == "SIN_SESION" ? Error(401, "Inicie sesión para continuar") : Error(502, error);
            return true;
        }

        private static Respuesta Salida(int estado, JsonNode nodo) => new(estado, Json, Encoding.UTF8.GetBytes(nodo.ToJsonString()));

        public static Respuesta Error(int estado, string mensaje) =>
            Salida(estado, new JsonObject { ["codigo"] = -1, ["mensaje"] = mensaje });
    }
}

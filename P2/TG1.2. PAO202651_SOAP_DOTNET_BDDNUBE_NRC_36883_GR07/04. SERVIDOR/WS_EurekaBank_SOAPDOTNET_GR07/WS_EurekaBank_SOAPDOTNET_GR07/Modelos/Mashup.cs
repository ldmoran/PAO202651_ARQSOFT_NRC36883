using System.Runtime.Serialization;

namespace ec.edu.monster.eureka.Modelos
{
    // Tipos SOAP del mashup (conversion de moneda, pagos con QR y agencias). Mismos nombres de elemento que el servidor Java.

    [DataContract(Name = "moneda", Namespace = Contrato.Namespace)]
    public class Moneda
    {
        [DataMember(Name = "codigo", Order = 1)] public string Codigo { get; set; } = "";
        [DataMember(Name = "nombre", Order = 2)] public string Nombre { get; set; } = "";
    }

    [DataContract(Name = "conversion", Namespace = Contrato.Namespace)]
    public class Conversion
    {
        [DataMember(Name = "de", Order = 1)] public string De { get; set; } = "";
        [DataMember(Name = "a", Order = 2)] public string A { get; set; } = "";
        [DataMember(Name = "monto", Order = 3)] public decimal Monto { get; set; }
        [DataMember(Name = "tasa", Order = 4)] public decimal Tasa { get; set; }
        [DataMember(Name = "resultado", Order = 5)] public decimal Resultado { get; set; }
        [DataMember(Name = "fecha", Order = 6, EmitDefaultValue = false)] public string? Fecha { get; set; }
        /// <summary>true si el proveedor no respondio y se uso la ultima tasa guardada (maximo 24 h).</summary>
        [DataMember(Name = "obsoleta", Order = 7)] public bool Obsoleta { get; set; }
    }

    [DataContract(Name = "agencia", Namespace = Contrato.Namespace)]
    public class Agencia
    {
        [DataMember(Name = "codigo", Order = 1)] public string Codigo { get; set; } = "";
        [DataMember(Name = "nombre", Order = 2)] public string Nombre { get; set; } = "";
        [DataMember(Name = "direccion", Order = 3)] public string Direccion { get; set; } = "";
        [DataMember(Name = "ciudad", Order = 4)] public string Ciudad { get; set; } = "";
        [DataMember(Name = "telefono", Order = 5, EmitDefaultValue = false)] public string? Telefono { get; set; }
        [DataMember(Name = "horario", Order = 6, EmitDefaultValue = false)] public string? Horario { get; set; }
        [DataMember(Name = "servicios", Order = 7, EmitDefaultValue = false)] public string? Servicios { get; set; }
        [DataMember(Name = "latitud", Order = 8)] public double Latitud { get; set; }
        [DataMember(Name = "longitud", Order = 9)] public double Longitud { get; set; }
    }

    [DataContract(Name = "establecimiento", Namespace = Contrato.Namespace)]
    public class Establecimiento
    {
        [DataMember(Name = "codigo", Order = 1)] public string Codigo { get; set; } = "";
        [DataMember(Name = "nombre", Order = 2)] public string Nombre { get; set; } = "";
        [DataMember(Name = "cuenta", Order = 3)] public string Cuenta { get; set; } = "";
        /// <summary>Codigo ISO de la moneda de la cuenta del establecimiento (PEN, USD).</summary>
        [DataMember(Name = "moneda", Order = 4)] public string Moneda { get; set; } = "";
        [DataMember(Name = "token", Order = 5)] public string Token { get; set; } = "";
    }

    [DataContract(Name = "pago", Namespace = Contrato.Namespace)]
    public class Pago
    {
        [DataMember(Name = "id", Order = 1)] public int Id { get; set; }
        [DataMember(Name = "fecha", Order = 2)] public string Fecha { get; set; } = "";
        [DataMember(Name = "establecimiento", Order = 3)] public string Establecimiento { get; set; } = "";
        [DataMember(Name = "cuentaOrigen", Order = 4)] public string CuentaOrigen { get; set; } = "";
        [DataMember(Name = "cuentaDestino", Order = 5)] public string CuentaDestino { get; set; } = "";
        [DataMember(Name = "importeOrigen", Order = 6)] public decimal ImporteOrigen { get; set; }
        [DataMember(Name = "monedaOrigen", Order = 7)] public string MonedaOrigen { get; set; } = "";
        [DataMember(Name = "importeDestino", Order = 8)] public decimal ImporteDestino { get; set; }
        [DataMember(Name = "monedaDestino", Order = 9)] public string MonedaDestino { get; set; } = "";
        [DataMember(Name = "tasa", Order = 10)] public decimal Tasa { get; set; }
        [DataMember(Name = "estado", Order = 11)] public string Estado { get; set; } = "";
        /// <summary>true si la solicitud ya se habia procesado antes (misma clave de idempotencia): no se cobro de nuevo.</summary>
        [DataMember(Name = "repetido", Order = 12)] public bool Repetido { get; set; }
    }

    /// <summary>Respuesta de convertirMoneda: codigo 1 = exito, -1 = error.</summary>
    [DataContract(Name = "resultado", Namespace = Contrato.Namespace)]
    public class ResultadoConversion
    {
        [DataMember(Name = "codigo", Order = 1)] public int Codigo { get; set; }
        [DataMember(Name = "mensaje", Order = 2)] public string Mensaje { get; set; } = "";
        [DataMember(Name = "conversion", Order = 3, EmitDefaultValue = false)] public Conversion? Conversion { get; set; }
    }

    /// <summary>Respuesta de pagarQr: codigo 1 = exito, -1 = error; "pago" solo viene si salio bien.</summary>
    [DataContract(Name = "resultado", Namespace = Contrato.Namespace)]
    public class ResultadoPago
    {
        [DataMember(Name = "codigo", Order = 1)] public int Codigo { get; set; }
        [DataMember(Name = "mensaje", Order = 2)] public string Mensaje { get; set; } = "";
        [DataMember(Name = "pago", Order = 3, EmitDefaultValue = false)] public Pago? Pago { get; set; }
        /// <summary>Estado HTTP equivalente (no viaja en el SOAP).</summary>
        [IgnoreDataMember] public int EstadoHttp { get; set; } = 200;

        public static ResultadoPago Exito(Pago p) => new()
        {
            Codigo = 1,
            Mensaje = p.Repetido ? "El pago ya estaba registrado; no se cobró de nuevo" : "Pago realizado",
            Pago = p
        };

        public static ResultadoPago Error(int http, string mensaje) => new() { Codigo = -1, Mensaje = mensaje, EstadoHttp = http };
    }
}

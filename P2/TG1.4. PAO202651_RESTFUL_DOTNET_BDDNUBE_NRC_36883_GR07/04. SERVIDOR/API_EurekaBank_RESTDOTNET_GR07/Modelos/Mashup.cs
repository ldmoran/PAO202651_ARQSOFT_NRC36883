namespace ec.edu.monster.eureka.Modelos
{
    // Respuestas JSON del mashup (conversion de moneda, pagos con QR y agencias). Solo datos, sin logica.

    public class Moneda
    {
        public string Codigo { get; set; } = "";
        public string Nombre { get; set; } = "";
    }

    public class Conversion
    {
        public string De { get; set; } = "";
        public string A { get; set; } = "";
        public decimal Monto { get; set; }
        public decimal Tasa { get; set; }
        public decimal Resultado { get; set; }
        public string? Fecha { get; set; }
        /// <summary>true si el proveedor no respondio y se uso la ultima tasa guardada (maximo 24 h).</summary>
        public bool Obsoleta { get; set; }
    }

    public class Agencia
    {
        public string Codigo { get; set; } = "";
        public string Nombre { get; set; } = "";
        public string Direccion { get; set; } = "";
        public string Ciudad { get; set; } = "";
        public string? Telefono { get; set; }
        public string? Horario { get; set; }
        public string? Servicios { get; set; }
        public double Latitud { get; set; }
        public double Longitud { get; set; }
    }

    public class Establecimiento
    {
        public string Codigo { get; set; } = "";
        public string Nombre { get; set; } = "";
        public string Cuenta { get; set; } = "";
        /// <summary>Codigo ISO de la moneda de la cuenta del establecimiento (PEN, USD).</summary>
        public string Moneda { get; set; } = "";
        public string Token { get; set; } = "";
    }

    public class Pago
    {
        public int Id { get; set; }
        public string Fecha { get; set; } = "";
        public string Establecimiento { get; set; } = "";
        public string CuentaOrigen { get; set; } = "";
        public string CuentaDestino { get; set; } = "";
        public decimal ImporteOrigen { get; set; }
        public string MonedaOrigen { get; set; } = "";
        public decimal ImporteDestino { get; set; }
        public string MonedaDestino { get; set; } = "";
        public decimal Tasa { get; set; }
        public string Estado { get; set; } = "";
        /// <summary>true si la solicitud ya se habia procesado antes (misma clave de idempotencia): no se cobro de nuevo.</summary>
        public bool Repetido { get; set; }
    }

    /// <summary>Respuesta de POST /api/pagos-qr: codigo 1 = exito, -1 = error; "pago" solo viene si salio bien.</summary>
    public class ResultadoPago
    {
        public int Codigo { get; set; }
        public string Mensaje { get; set; } = "";
        public Pago? Pago { get; set; }
        /// <summary>Estado HTTP que le corresponde (no viaja en el JSON).</summary>
        [System.Text.Json.Serialization.JsonIgnore]
        public int EstadoHttp { get; set; } = 200;

        public static ResultadoPago Exito(Pago p) => new()
        {
            Codigo = 1,
            Mensaje = p.Repetido ? "El pago ya estaba registrado; no se cobró de nuevo" : "Pago realizado",
            Pago = p
        };

        public static ResultadoPago Error(int http, string mensaje) => new() { Codigo = -1, Mensaje = mensaje, EstadoHttp = http };
    }

    public class PagoQrRequest
    {
        public string? Token { get; set; }
        public string? CuentaOrigen { get; set; }
        public decimal? Monto { get; set; }
        public string? ClaveIdempotencia { get; set; }
    }
}

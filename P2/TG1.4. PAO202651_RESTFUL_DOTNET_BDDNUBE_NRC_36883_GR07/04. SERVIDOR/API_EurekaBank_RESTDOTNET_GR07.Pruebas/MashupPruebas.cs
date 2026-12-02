using System.Net;
using System.Net.Http.Json;
using System.Text.Json;
using ec.edu.monster.eureka.Controladores;
using ec.edu.monster.eureka.Datos;
using ec.edu.monster.eureka.Integracion;
using ec.edu.monster.eureka.Modelos;
using ec.edu.monster.eureka.Servicios;
using Microsoft.AspNetCore.Mvc.Testing;

namespace API_EurekaBank_RESTDOTNET_GR07.Pruebas
{
    /// <summary>Tasas fijas para las pruebas (sin internet). 1 USD = 3.5 PEN.</summary>
    public sealed class TasasFijas : IProveedorTasas
    {
        public bool Falla { get; set; }

        public Tasa Obtener(string de, string a)
        {
            if (Falla) throw new TasaNoDisponibleException("sin tasa");
            if (de == a) return new Tasa(de, a, 1m, null, false);
            if (de == "USD" && a == "PEN") return new Tasa(de, a, 3.5m, "2026-12-01", false);
            if (de == "PEN" && a == "USD") return new Tasa(de, a, 0.25m, "2026-12-01", false);
            return new Tasa(de, a, 2m, "2026-12-01", false);
        }
    }

    public class MashupPruebas : IDisposable
    {
        private const string TokenE1 = "a3f15d8e-9a21-4e72-8d51-3c7f6b2a91d0"; // PEN, cuenta 00100005
        private const string TokenE2 = "7f3c2b1a-5d4e-4a69-8b21-0c9e8d7f6a55"; // USD, cuenta 00200003

        private readonly BaseTemporal bd = new(true);
        private readonly TasasFijas tasas = new();
        private readonly ServicioMashup servicio;

        public MashupPruebas() => servicio = new ServicioMashup(new MashupRepositorio(bd), tasas);

        public void Dispose() => bd.Dispose();

        [Fact]
        public void ConvierteConLaTasa()
        {
            var c = servicio.Convertir("usd", "PEN", 10m);
            Assert.Equal(35.00m, c.Resultado);
            Assert.Equal(3.5m, c.Tasa);
        }

        [Fact]
        public void RechazaMonedaOMontoInvalidos()
        {
            Assert.Throws<ReglaNegocio>(() => servicio.Convertir("XXX", "USD", 1m));
            Assert.Throws<ReglaNegocio>(() => servicio.Convertir("USD", "PEN", 0m));
            Assert.Throws<ReglaNegocio>(() => servicio.Convertir("USD", "PEN", 2_000_000m));
        }

        [Fact]
        public void SinTasaLanzaExcepcion()
        {
            tasas.Falla = true;
            Assert.Throws<TasaNoDisponibleException>(() => servicio.Convertir("USD", "PEN", 1m));
        }

        [Fact]
        public void ListaSoloAgenciasActivas()
        {
            var l = servicio.Agencias();
            Assert.Equal(6, l.Count);
            Assert.DoesNotContain(l, a => a.Codigo == "AGE007");
        }

        [Fact]
        public void IdentificaElQr()
        {
            Assert.Equal("E001", servicio.Identificar(TokenE1)!.Codigo);
            Assert.Null(servicio.Identificar("00000000-0000-0000-0000-000000000000"));
            Assert.Null(servicio.Identificar("no-es-token"));
        }

        [Fact]
        public void PagoEnLaMismaMoneda()
        {
            var r = servicio.Pagar(TokenE1, "00100001", 100m, "pago-misma-moneda-1");
            Assert.Equal(1, r.Codigo);
            Assert.Equal(6900m, bd.Saldo("00100001"));
            Assert.Equal(1600m, bd.Saldo("00100005"));
            Assert.Equal(1, bd.Contar("pago_qr"));
        }

        [Fact]
        public void PagoEntreMonedasDebitaElEquivalente()
        {
            // cuenta USD paga a un comercio en PEN: 350 PEN = 100 USD (0.25 PEN->USD => 350/0.285..) se usa tasa USD->PEN = 3.5
            var r = servicio.Pagar(TokenE1, "00200001", 350m, "pago-cruzado-0001");
            Assert.Equal(1, r.Codigo);
            Assert.Equal(100m, r.Pago!.ImporteOrigen);
            Assert.Equal(5900m, bd.Saldo("00200001"));
            Assert.Equal(1850m, bd.Saldo("00100005"));
        }

        [Fact]
        public void LaMismaClaveNoCobraDosVeces()
        {
            servicio.Pagar(TokenE1, "00100001", 50m, "pago-repetido-01");
            var r = servicio.Pagar(TokenE1, "00100001", 50m, "pago-repetido-01");
            Assert.Equal(1, r.Codigo);
            Assert.True(r.Pago!.Repetido);
            Assert.Equal(6950m, bd.Saldo("00100001"));
            Assert.Equal(1, bd.Contar("pago_qr"));
        }

        [Fact]
        public void ClaveReusadaConOtroMontoSeRechaza()
        {
            servicio.Pagar(TokenE1, "00100001", 50m, "pago-reusada-001");
            var r = servicio.Pagar(TokenE1, "00100001", 60m, "pago-reusada-001");
            Assert.Equal(422, r.EstadoHttp);
            Assert.Equal(6950m, bd.Saldo("00100001"));
        }

        [Fact]
        public void SaldoInsuficienteNoMueveNada()
        {
            var r = servicio.Pagar(TokenE1, "00100001", 900_000m, "pago-sin-saldo-01");
            Assert.Equal(-1, r.Codigo);
            Assert.Equal(7000m, bd.Saldo("00100001"));
            Assert.Equal(1500m, bd.Saldo("00100005"));
            Assert.Equal(0, bd.Contar("pago_qr"));
        }

        [Fact]
        public void ValidaDatosDeEntrada()
        {
            Assert.Equal(400, servicio.Pagar(TokenE1, "", 10m, "pago-valida-0001").EstadoHttp);
            Assert.Equal(400, servicio.Pagar(TokenE1, "00100001", 0m, "pago-valida-0002").EstadoHttp);
            Assert.Equal(400, servicio.Pagar(TokenE1, "00100001", 10m, "x").EstadoHttp);
            Assert.Equal(422, servicio.Pagar("00000000-0000-0000-0000-000000000000", "00100001", 10m, "pago-valida-0003").EstadoHttp);
            Assert.Equal(422, servicio.Pagar(TokenE1, "99999999", 10m, "pago-valida-0004").EstadoHttp);
        }

        [Fact]
        public void SinTasaElPagoCruzadoDa503()
        {
            tasas.Falla = true;
            Assert.Equal(503, servicio.Pagar(TokenE1, "00200001", 10m, "pago-sin-tasa-01").EstadoHttp);
        }

        [Fact]
        public void HistorialPorCuenta()
        {
            servicio.Pagar(TokenE2, "00100001", 10m, "pago-historial-1");
            Assert.Single(servicio.Historial("00100001"));
            Assert.Empty(servicio.Historial("00200001"));
            Assert.Single(servicio.Historial(null));
        }

        [Fact]
        public void GeneraElPngDelQr()
        {
            var png = QrGenerador.Png(QrGenerador.ContenidoPara(TokenE1));
            Assert.Equal(0x89, png[0]);
            Assert.Equal((byte)'P', png[1]);
            Assert.Equal(TokenE1, QrGenerador.ExtraerToken("EUREKABANK|PAY|" + TokenE1.ToUpperInvariant()));
            Assert.Null(QrGenerador.ExtraerToken("otra cosa"));
        }
    }

    /// <summary>La API completa por HTTP con la base temporal que incluye el mashup.</summary>
    [Collection("rest")]
    public sealed class MashupRestPruebas : IDisposable
    {
        private const string TokenE1 = "a3f15d8e-9a21-4e72-8d51-3c7f6b2a91d0";

        private readonly BaseTemporal bd = new(true);
        private readonly WebApplicationFactory<Program> fabrica;
        private readonly HttpClient http;

        public MashupRestPruebas()
        {
            BaseDatos.Configurar(bd);
            MashupController.Tasas = new TasasFijas();
            fabrica = new WebApplicationFactory<Program>();
            http = fabrica.CreateClient();
        }

        public void Dispose()
        {
            http.Dispose();
            fabrica.Dispose();
            bd.Dispose();
        }

        private static async Task<JsonElement> Cuerpo(HttpResponseMessage r) =>
            JsonDocument.Parse(await r.Content.ReadAsStringAsync()).RootElement;

        [Fact]
        public async Task ConvierteMoneda()
        {
            var r = await http.GetAsync("/api/conversion?de=USD&a=PEN&monto=10");
            Assert.Equal(HttpStatusCode.OK, r.StatusCode);
            Assert.Equal(35.00m, (await Cuerpo(r)).GetProperty("resultado").GetDecimal());
        }

        [Fact]
        public async Task ConversionConMontoMalo()
        {
            Assert.Equal(HttpStatusCode.BadRequest, (await http.GetAsync("/api/conversion?de=USD&a=PEN&monto=abc")).StatusCode);
            Assert.Equal(HttpStatusCode.UnprocessableEntity, (await http.GetAsync("/api/conversion?de=USD&a=ZZZ&monto=5")).StatusCode);
        }

        [Fact]
        public async Task ListaAgenciasYEstablecimientos()
        {
            Assert.Equal(6, (await Cuerpo(await http.GetAsync("/api/agencias"))).GetArrayLength());
            Assert.Equal(2, (await Cuerpo(await http.GetAsync("/api/establecimientos"))).GetArrayLength());
        }

        [Fact]
        public async Task QrYSuImagen()
        {
            var r = await http.GetAsync("/api/qr/" + TokenE1);
            Assert.Equal(HttpStatusCode.OK, r.StatusCode);
            Assert.Equal("E001", (await Cuerpo(r)).GetProperty("codigo").GetString());
            var png = await http.GetAsync($"/api/qr/{TokenE1}/png");
            Assert.Equal("image/png", png.Content.Headers.ContentType!.MediaType);
            Assert.Equal(HttpStatusCode.NotFound, (await http.GetAsync("/api/qr/00000000-0000-0000-0000-000000000000")).StatusCode);
        }

        [Fact]
        public async Task PagaConElTextoDelQrYReintentaSinCobrarDeNuevo()
        {
            var solicitud = new { token = "EUREKABANK|PAY|" + TokenE1, cuentaOrigen = "00100001", monto = 25.5, claveIdempotencia = "rest-pago-000001" };
            var r1 = await http.PostAsJsonAsync("/api/pagos-qr", solicitud);
            Assert.Equal(HttpStatusCode.OK, r1.StatusCode);
            var j1 = await Cuerpo(r1);
            Assert.Equal(1, j1.GetProperty("codigo").GetInt32());
            Assert.False(j1.GetProperty("pago").GetProperty("repetido").GetBoolean());
            var r2 = await http.PostAsJsonAsync("/api/pagos-qr", solicitud);
            Assert.True((await Cuerpo(r2)).GetProperty("pago").GetProperty("repetido").GetBoolean());
            Assert.Equal(6974.5m, bd.Saldo("00100001"));
            var h = await Cuerpo(await http.GetAsync("/api/pagos-qr?cuenta=00100001"));
            Assert.Equal(1, h.GetArrayLength());
        }

        [Fact]
        public async Task PagoInvalidoDevuelveErrorSinCaerElServidor()
        {
            var r = await http.PostAsJsonAsync("/api/pagos-qr", new { token = TokenE1, cuentaOrigen = "00100001", monto = -1, claveIdempotencia = "rest-pago-000002" });
            Assert.Equal(HttpStatusCode.BadRequest, r.StatusCode);
            Assert.Equal(-1, (await Cuerpo(r)).GetProperty("codigo").GetInt32());
        }
    }
}

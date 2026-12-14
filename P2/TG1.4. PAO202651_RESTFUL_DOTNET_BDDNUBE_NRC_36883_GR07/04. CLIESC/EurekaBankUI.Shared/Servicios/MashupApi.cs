using ec.edu.monster.Cliente.Servicios;

namespace ec.edu.monster.Cliente.Servicios
{
    /// <summary>Llamadas del mashup (conversion, pagos con QR, agencias) al servicio REST de EurekaBank, con la sesion del usuario.</summary>
    public static class MashupApi
    {
        public record Respuesta(int Estado, string Tipo, byte[] Cuerpo);

        public static async Task<Respuesta> Atender(SesionCliente sesion, string metodo, string ruta, string? cuerpo)
        {
            var r = await sesion.Reenviar(new HttpMethod(metodo), "api/" + ruta, cuerpo);
            return new Respuesta(r.Estado, r.Tipo, r.Cuerpo);
        }
    }
}

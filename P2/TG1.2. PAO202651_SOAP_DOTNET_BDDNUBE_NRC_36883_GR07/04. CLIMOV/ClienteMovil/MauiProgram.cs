using ec.edu.monster.Cliente.Servicios;
using Microsoft.Extensions.Logging;

namespace ClienteMovil
{
    public static class MauiProgram
    {
        /// <summary>
        /// En el emulador de Android, 10.0.2.2 es el equipo donde corre el servidor SOAP.
        /// En un telefono real se cambia en el campo "Servidor" de la pantalla de inicio de sesion.
        /// </summary>
        public const string UrlServidorEmulador = "http://10.0.2.2:5081/WSEurekaBank";

        public static MauiApp CreateMauiApp()
        {
            var builder = MauiApp.CreateBuilder();
            builder.UseMauiApp<App>();

            builder.Services.AddMauiBlazorWebView();
            builder.Services.AgregarClienteEureka(UrlServidorEmulador);

            // Mashup (conversion, pago QR y agencias) en el menu del panel
            var enlaces = new EnlacesMenu();
            enlaces.Enlaces.Add(("Conversión", "/mashup/conversion"));
            enlaces.Enlaces.Add(("Pago QR", "/mashup/pago"));
            enlaces.Enlaces.Add(("Agencias", "/mashup/agencias"));
            builder.Services.AddSingleton(enlaces);
#if DEBUG
            builder.Logging.AddDebug();
#endif
            return builder.Build();
        }
    }
}

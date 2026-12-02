using ClienteWeb.Components;
using ec.edu.monster.Cliente.Modelos;
using ec.edu.monster.Cliente.Servicios;

// Cliente web de "Conversion de Unidades Monster" (Blazor Server). El navegador nunca habla SOAP
// ni conoce el token: este servidor web llama al servicio SOAP y guarda el token en la sesion
// (circuito) de cada usuario.
//
// URL del servicio SOAP: variable EUREKA_URL o http://localhost:5081/WSEurekaBank
var builder = WebApplication.CreateBuilder(args);

if (string.IsNullOrWhiteSpace(Environment.GetEnvironmentVariable("ASPNETCORE_URLS"))
    && !args.Any(a => a.StartsWith("--urls", StringComparison.OrdinalIgnoreCase)))
{
    builder.WebHost.UseUrls("http://localhost:5090");
}

builder.WebHost.UseStaticWebAssets(); // sirve _content/... de la libreria compartida en cualquier entorno

builder.Services.AddRazorComponents()
    .AddInteractiveServerComponents();
builder.Services.AgregarClienteEureka();

// Enlaces del mashup en el menu del panel (el escritorio y el movil no los registran).
var enlaces = new EnlacesMenu();
enlaces.Enlaces.Add(("Conversión", "/mashup/conversion"));
enlaces.Enlaces.Add(("Pago QR", "/mashup/pago"));
enlaces.Enlaces.Add(("Agencias", "/mashup/agencias"));
builder.Services.AddSingleton(enlaces);

var app = builder.Build();

if (!app.Environment.IsDevelopment())
{
    app.UseExceptionHandler("/Error", createScopeForErrors: true);
}
app.UseStatusCodePagesWithReExecute("/not-found", createScopeForStatusCodePages: true);

app.UseAntiforgery();

app.MapStaticAssets();
app.MapRazorComponents<App>()
    .AddInteractiveServerRenderMode()
    .AddAdditionalAssemblies(typeof(SesionCliente).Assembly);

// Imagen PNG del QR de un establecimiento (no lleva datos del usuario, solo el codigo publico del comercio).
app.MapGet("/mashup/qr/{token}/png", async (string token) =>
{
    if (!System.Text.RegularExpressions.Regex.IsMatch(token, "^[0-9a-fA-F-]{36}$")) return Results.NotFound();
    var (doc, error) = await new SoapClient(SoapClient.UrlConfigurada()).Operacion("imagenQr", ("codigo", token));
    var b64 = doc?.Descendants().FirstOrDefault(e => e.Name.LocalName == "png")?.Value.Trim();
    return error != null || string.IsNullOrEmpty(b64) ? Results.NotFound() : Results.File(Convert.FromBase64String(b64), "image/png");
});

app.Run();

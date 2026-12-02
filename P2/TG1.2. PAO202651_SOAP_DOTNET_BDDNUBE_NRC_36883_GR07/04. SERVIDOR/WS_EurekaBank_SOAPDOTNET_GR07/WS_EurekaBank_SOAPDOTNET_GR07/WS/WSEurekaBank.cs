using CoreWCF;
using ec.edu.monster.eureka.Datos;
using ec.edu.monster.eureka.Integracion;
using ec.edu.monster.eureka.Modelos;
using ec.edu.monster.eureka.Servicios;

namespace ec.edu.monster.eureka.WS
{
    /// <summary>
    /// Contrato SOAP de EurekaBank. Es el mismo que publica el servidor Java (mismo espacio de nombres y operaciones),
    /// asi que cualquier cliente funciona con los dos servidores cambiando solo la URL.
    /// </summary>
    [ServiceContract(Name = "WSEurekaBank", Namespace = Contrato.Namespace)]
    public interface IWSEurekaBank
    {
        [OperationContract(Name = "iniciarSesion")]
        [return: MessageParameter(Name = "resultado")]
        bool IniciarSesion(string usuario, string contrasena);

        [OperationContract(Name = "traerCuentasConClientes")]
        List<DatosCuenta> TraerCuentasConClientes();

        [OperationContract(Name = "traerMovimientos")]
        List<MovimientoData> TraerMovimientos(string cuenta);

        [OperationContract(Name = "tipoMovimientosPermitidos")]
        List<string> TipoMovimientosPermitidos();

        [OperationContract(Name = "regMovimiento")]
        ResultadoOperacion RegMovimiento(string cuentaOrigen, string cuentaDestino, string tipo, double importe);

        // ---- mashup: conversion de moneda (Frankfurter), pago con QR y agencias ----
        [OperationContract(Name = "monedasConversion")]
        List<Moneda> MonedasConversion();

        [OperationContract(Name = "convertirMoneda")]
        [return: MessageParameter(Name = "resultado")]
        ResultadoConversion ConvertirMoneda(string de, string a, double monto);

        [OperationContract(Name = "traerAgencias")]
        List<Agencia> TraerAgencias();

        [OperationContract(Name = "traerEstablecimientos")]
        List<Establecimiento> TraerEstablecimientos();

        [OperationContract(Name = "identificarQr")]
        [return: MessageParameter(Name = "establecimiento")]
        Establecimiento? IdentificarQr(string codigo);

        [OperationContract(Name = "imagenQr")]
        [return: MessageParameter(Name = "png")]
        byte[] ImagenQr(string codigo);

        [OperationContract(Name = "pagarQr")]
        [return: MessageParameter(Name = "resultado")]
        ResultadoPago PagarQr(string codigo, string cuentaOrigen, double monto, string claveIdempotencia);

        [OperationContract(Name = "historialPagosQr")]
        List<Pago> HistorialPagosQr(string cuenta);
    }

    public class WSEurekaBank : IWSEurekaBank
    {
        /// <summary>Las pruebas cambian el proveedor de tasas por uno fijo (sin internet).</summary>
        public static IProveedorTasas Tasas { get; set; } = new FrankfurterClient();

        private readonly ServicioEureka servicio = new(new EurekaRepositorio(BaseDatos.Fuente));
        private ServicioMashup Mashup() => new(new MashupRepositorio(BaseDatos.Fuente), Tasas);

        public bool IniciarSesion(string usuario, string contrasena)
        {
            try { return servicio.IniciarSesion(usuario, contrasena); } catch (Exception) { return false; }
        }

        public List<DatosCuenta> TraerCuentasConClientes()
        {
            try { return servicio.Cuentas(); } catch (Exception) { return new(); }
        }

        public List<MovimientoData> TraerMovimientos(string cuenta)
        {
            try { return servicio.Movimientos(cuenta); } catch (Exception) { return new(); }
        }

        public List<string> TipoMovimientosPermitidos() => ServicioEureka.TiposPermitidos.ToList();

        public ResultadoOperacion RegMovimiento(string cuentaOrigen, string cuentaDestino, string tipo, double importe) =>
            servicio.Registrar(cuentaOrigen, cuentaDestino, tipo, importe);

        // ------------------------------------------------------------------ mashup
        public List<Moneda> MonedasConversion() => ServicioMashup.Monedas.ToList();

        /// <summary>Convierte un monto con la tasa de Frankfurter. codigo 1 = exito, -1 = error (ver mensaje).</summary>
        public ResultadoConversion ConvertirMoneda(string de, string a, double monto)
        {
            var r = new ResultadoConversion();
            try
            {
                if (double.IsNaN(monto) || double.IsInfinity(monto)) throw new ReglaNegocio("El monto debe ser un número");
                r.Conversion = Mashup().Convertir(de, a, (decimal)monto);
                r.Codigo = 1;
                r.Mensaje = "Conversión realizada";
            }
            catch (Exception e) when (e is ReglaNegocio or TasaNoDisponibleException)
            {
                r.Codigo = -1;
                r.Mensaje = e.Message;
            }
            catch (Exception)
            {
                r.Codigo = -1;
                r.Mensaje = "Error interno del servidor";
            }
            return r;
        }

        public List<Agencia> TraerAgencias()
        {
            try { return Mashup().Agencias(); } catch (Exception) { return new(); }
        }

        public List<Establecimiento> TraerEstablecimientos()
        {
            try { return Mashup().Establecimientos(); } catch (Exception) { return new(); }
        }

        /// <summary>Establecimiento dueno del QR (acepta el token o el texto completo EUREKABANK|PAY|token); nada si no es valido.</summary>
        public Establecimiento? IdentificarQr(string codigo)
        {
            try { return Mashup().Identificar(QrGenerador.ExtraerToken(codigo) ?? codigo); } catch (Exception) { return null; }
        }

        /// <summary>Imagen PNG del QR del establecimiento (arreglo vacio si el codigo no es valido).</summary>
        public byte[] ImagenQr(string codigo)
        {
            try
            {
                var limpio = QrGenerador.ExtraerToken(codigo) ?? codigo;
                return Mashup().Identificar(limpio) is null ? Array.Empty<byte>() : QrGenerador.Png(QrGenerador.ContenidoPara(limpio.ToLowerInvariant()));
            }
            catch (Exception) { return Array.Empty<byte>(); }
        }

        /// <summary>Paga un QR. "monto" es lo que recibe el comercio; la misma claveIdempotencia no cobra dos veces.</summary>
        public ResultadoPago PagarQr(string codigo, string cuentaOrigen, double monto, string claveIdempotencia)
        {
            if (double.IsNaN(monto) || double.IsInfinity(monto)) return ResultadoPago.Error(400, "El monto debe ser un número");
            return Mashup().Pagar(QrGenerador.ExtraerToken(codigo) ?? codigo, cuentaOrigen, (decimal)monto, claveIdempotencia);
        }

        public List<Pago> HistorialPagosQr(string cuenta)
        {
            try { return Mashup().Historial(cuenta); } catch (Exception) { return new(); }
        }
    }
}

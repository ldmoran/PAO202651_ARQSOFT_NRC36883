using System.Data.Common;
using ec.edu.monster.eureka.Modelos;
using Microsoft.Data.SqlClient;
using static ec.edu.monster.eureka.Datos.EurekaRepositorio;

namespace ec.edu.monster.eureka.Datos
{
    /// <summary>SQL del mashup: agencias, establecimientos con QR y pagos. El pago mueve el dinero en una sola transaccion.</summary>
    public class MashupRepositorio
    {
        /// <summary>Codigo de moneda de EurekaBank (01, 02) a codigo ISO que entiende Frankfurter.</summary>
        private static readonly Dictionary<string, string> Iso = new() { ["01"] = "PEN", ["02"] = "USD" };

        private const string SelectPago = @"SELECT p.id_pago, p.fecha_hora, e.nombre, p.cuenta_origen, p.cuenta_destino, p.importe_origen,
            p.moneda_origen, p.importe_destino, p.moneda_destino, p.tasa, p.estado FROM pago_qr p
            JOIN establecimiento e ON e.cod_establecimiento = p.cod_establecimiento ";

        private readonly IFuenteDatos fuente;

        public MashupRepositorio(IFuenteDatos fuente) => this.fuente = fuente;

        public static string? CodigoIso(string? codMoneda) => codMoneda is not null && Iso.TryGetValue(codMoneda.Trim(), out var v) ? v : null;

        public List<Agencia> Agencias()
        {
            const string sql = @"SELECT cod_agencia, nombre, direccion, ciudad, telefono, horario, servicios, latitud, longitud
                FROM agencia WHERE estado = 'ACTIVA' ORDER BY cod_agencia";
            var lista = new List<Agencia>();
            using var cn = fuente.Abrir();
            using var c = Cmd(cn, sql);
            using var r = c.ExecuteReader();
            while (r.Read())
            {
                lista.Add(new Agencia
                {
                    Codigo = r.GetString(0).Trim(),
                    Nombre = r.GetString(1),
                    Direccion = r.GetString(2),
                    Ciudad = r.GetString(3),
                    Telefono = r.IsDBNull(4) ? null : r.GetString(4),
                    Horario = r.IsDBNull(5) ? null : r.GetString(5),
                    Servicios = r.IsDBNull(6) ? null : r.GetString(6),
                    Latitud = (double)r.GetDecimal(7),
                    Longitud = (double)r.GetDecimal(8)
                });
            }
            return lista;
        }

        /// <summary>Establecimientos activos con su codigo QR vigente. Si se indica un token, solo ese.</summary>
        public List<Establecimiento> Establecimientos(string? token)
        {
            var sql = @"SELECT e.cod_establecimiento, e.nombre, e.cod_cuenta, c.cod_moneda, q.token FROM establecimiento e
                JOIN codigo_qr q ON q.cod_establecimiento = e.cod_establecimiento JOIN cuenta c ON c.cod_cuenta = e.cod_cuenta
                WHERE e.estado = 'ACTIVO' AND q.estado = 'ACTIVO' AND c.estado = 'ACTIVO' " + (token is not null ? "AND q.token = @t " : "")
                + "ORDER BY e.cod_establecimiento";
            var lista = new List<Establecimiento>();
            using var cn = fuente.Abrir();
            using var c = token is not null ? Cmd(cn, sql, null, ("@t", token)) : Cmd(cn, sql);
            using var r = c.ExecuteReader();
            while (r.Read())
            {
                lista.Add(new Establecimiento
                {
                    Codigo = r.GetString(0).Trim(),
                    Nombre = r.GetString(1),
                    Cuenta = r.GetString(2).Trim(),
                    Moneda = CodigoIso(r.GetString(3)) ?? "",
                    Token = r.GetString(4).Trim()
                });
            }
            return lista;
        }

        /// <summary>Moneda ISO de una cuenta activa, o null si no existe o no esta activa.</summary>
        public string? MonedaDeCuenta(string cuenta)
        {
            using var cn = fuente.Abrir();
            using var c = Cmd(cn, "SELECT cod_moneda FROM cuenta WHERE cod_cuenta = @c AND estado = 'ACTIVO'", null, ("@c", cuenta));
            return c.ExecuteScalar() is string m ? CodigoIso(m) : null;
        }

        public Pago? PagoPorClave(string clave)
        {
            using var cn = fuente.Abrir();
            return PagoPorClave(cn, null, clave);
        }

        private static Pago? PagoPorClave(DbConnection cn, DbTransaction? tx, string clave)
        {
            // Dentro de la transaccion se bloquea el rango de la clave: dos pagos simultaneos con la misma clave no pasan a la vez.
            var sql = SelectPago.Replace("FROM pago_qr p", tx is null ? "FROM pago_qr p" : "FROM pago_qr p WITH (UPDLOCK, HOLDLOCK)")
                + "WHERE p.clave_idempotencia = @k";
            using var c = Cmd(cn, sql, tx, ("@k", clave));
            using var r = c.ExecuteReader();
            return r.Read() ? Leer(r) : null;
        }

        public List<Pago> Historial(string? cuenta)
        {
            var filtrar = !string.IsNullOrWhiteSpace(cuenta);
            var lista = new List<Pago>();
            using var cn = fuente.Abrir();
            using var c = Cmd(cn, SelectPago + (filtrar ? "WHERE p.cuenta_origen = @c " : "") + "ORDER BY p.id_pago DESC", null,
                filtrar ? new[] { ("@c", (object?)cuenta!.Trim()) } : Array.Empty<(string, object?)>());
            using var r = c.ExecuteReader();
            while (r.Read()) lista.Add(Leer(r));
            return lista;
        }

        /// <summary>
        /// Cobra el pago: debita la cuenta origen, acredita la del establecimiento y guarda el pago, todo o nada. Si la clave de
        /// idempotencia ya existe devuelve el pago original (marcado como repetido) sin mover dinero.
        /// </summary>
        public Pago Pagar(Establecimiento est, string origen, decimal importeOrigen, string monedaOrigen, decimal importeDestino,
            decimal tasa, string clave, string empleado)
        {
            if (origen == est.Cuenta) throw new ReglaNegocio("No se puede pagar a una cuenta del mismo establecimiento.");
            using var cn = fuente.Abrir();
            using var tx = cn.BeginTransaction();
            try
            {
                var previo = PagoPorClave(cn, tx, clave);
                if (previo is not null)
                {
                    tx.Rollback();
                    if (previo.CuentaOrigen != origen || previo.ImporteDestino != importeDestino)
                        throw new ReglaNegocio("Esa clave de idempotencia ya se usó con otro pago.");
                    previo.Repetido = true;
                    return previo;
                }
                using (var c = Cmd(cn, "SELECT 1 FROM usuario WHERE cod_empleado = @e AND estado = 'ACTIVO'", tx, ("@e", empleado)))
                {
                    if (c.ExecuteScalar() is null) throw new ReglaNegocio($"El empleado {empleado} no existe o no esta activo.");
                }
                // Las cuentas se bloquean siempre en el mismo orden (por codigo) para evitar interbloqueos entre pagos cruzados.
                var pasos = new List<(Paso Paso, decimal Importe)>
                {
                    (new Paso(origen, "009", false, est.Cuenta), importeOrigen),
                    (new Paso(est.Cuenta, "008", true, origen), importeDestino)
                };
                foreach (var (paso, importe) in pasos.OrderBy(p => p.Paso.Cuenta, StringComparer.Ordinal))
                    Aplicar(cn, tx, paso, importe, empleado);
                var ahora = DateTime.Now;
                int id;
                using (var c = Cmd(cn, @"INSERT INTO pago_qr (clave_idempotencia, token, cod_establecimiento, cuenta_origen, cuenta_destino, importe_origen,
                    moneda_origen, importe_destino, moneda_destino, tasa, cod_empleado, fecha_hora, estado)
                    VALUES (@k, @t, @e, @o, @d, @io, @mo, @id, @md, @ta, @em, @f, 'EXITOSO'); SELECT CAST(SCOPE_IDENTITY() AS INT);", tx,
                    ("@k", clave), ("@t", est.Token), ("@e", est.Codigo), ("@o", origen), ("@d", est.Cuenta), ("@io", importeOrigen),
                    ("@mo", monedaOrigen), ("@id", importeDestino), ("@md", est.Moneda), ("@ta", tasa), ("@em", empleado), ("@f", ahora)))
                {
                    id = (int)c.ExecuteScalar()!;
                }
                tx.Commit();
                return new Pago
                {
                    Id = id,
                    Fecha = ahora.ToString("yyyy-MM-dd'T'HH:mm:ss"),
                    Establecimiento = est.Nombre,
                    CuentaOrigen = origen,
                    CuentaDestino = est.Cuenta,
                    ImporteOrigen = importeOrigen,
                    MonedaOrigen = monedaOrigen,
                    ImporteDestino = importeDestino,
                    MonedaDestino = est.Moneda,
                    Tasa = Limpiar(tasa),
                    Estado = "EXITOSO"
                };
            }
            catch
            {
                try { tx.Rollback(); } catch (InvalidOperationException) { /* ya estaba cerrada */ }
                throw;
            }
        }

        /// <summary>Quita ceros sobrantes de la tasa (3.50000000 pasa a 3.5).</summary>
        private static decimal Limpiar(decimal valor) => valor / 1.000000000000000000000000000000000m;

        private static Pago Leer(DbDataReader r) => new()
        {
            Id = r.GetInt32(0),
            Fecha = r.GetDateTime(1).ToString("yyyy-MM-dd'T'HH:mm:ss"),
            Establecimiento = r.GetString(2),
            CuentaOrigen = r.GetString(3).Trim(),
            CuentaDestino = r.GetString(4).Trim(),
            ImporteOrigen = r.GetDecimal(5),
            MonedaOrigen = r.GetString(6).Trim(),
            ImporteDestino = r.GetDecimal(7),
            MonedaDestino = r.GetString(8).Trim(),
            Tasa = Limpiar(r.GetDecimal(9)),
            Estado = r.GetString(10)
        };
    }
}

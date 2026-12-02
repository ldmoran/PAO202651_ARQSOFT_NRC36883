package ec.edu.monster.eureka.repositorios;

import ec.edu.monster.eureka.db.FuenteDatos;
import ec.edu.monster.eureka.modelos.Mashup.Agencia;
import ec.edu.monster.eureka.modelos.Mashup.Establecimiento;
import ec.edu.monster.eureka.modelos.Mashup.Pago;
import ec.edu.monster.eureka.repositorios.EurekaRepositorio.ReglaNegocio;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** SQL del mashup: agencias, establecimientos con QR y pagos. El pago mueve el dinero en una sola transaccion. */
public class MashupRepositorio {

    /** Codigo de moneda de EurekaBank (01, 02) a codigo ISO que entiende Frankfurter. */
    private static final Map<String, String> ISO = Map.of("01", "PEN", "02", "USD");

    private static final String SELECT_PAGO = "SELECT p.id_pago, p.fecha_hora, e.nombre, p.cuenta_origen, p.cuenta_destino, p.importe_origen, "
            + "p.moneda_origen, p.importe_destino, p.moneda_destino, p.tasa, p.estado, p.token, p.clave_idempotencia "
            + "FROM pago_qr p JOIN establecimiento e ON e.cod_establecimiento = p.cod_establecimiento ";

    private final FuenteDatos fuente;
    private final EurekaRepositorio bancario;

    public MashupRepositorio(FuenteDatos fuente) {
        this.fuente = fuente;
        this.bancario = new EurekaRepositorio(fuente);
    }

    public static String iso(String codMoneda) {
        return ISO.get(codMoneda == null ? "" : codMoneda.trim());
    }

    public List<Agencia> agencias() throws SQLException {
        String sql = "SELECT cod_agencia, nombre, direccion, ciudad, telefono, horario, servicios, latitud, longitud FROM agencia "
                + "WHERE estado = 'ACTIVA' ORDER BY cod_agencia";
        List<Agencia> lista = new ArrayList<>();
        try (Connection cn = fuente.obtenerConexion(); PreparedStatement ps = cn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Agencia a = new Agencia();
                a.codigo = rs.getString(1).trim();
                a.nombre = rs.getString(2);
                a.direccion = rs.getString(3);
                a.ciudad = rs.getString(4);
                a.telefono = rs.getString(5);
                a.horario = rs.getString(6);
                a.servicios = rs.getString(7);
                a.latitud = rs.getBigDecimal(8).doubleValue();
                a.longitud = rs.getBigDecimal(9).doubleValue();
                lista.add(a);
            }
        }
        return lista;
    }

    /** Establecimientos activos con su codigo QR vigente. Si se indica un token, solo ese. */
    public List<Establecimiento> establecimientos(String token) throws SQLException {
        String sql = "SELECT e.cod_establecimiento, e.nombre, e.cod_cuenta, c.cod_moneda, q.token FROM establecimiento e "
                + "JOIN codigo_qr q ON q.cod_establecimiento = e.cod_establecimiento JOIN cuenta c ON c.cod_cuenta = e.cod_cuenta "
                + "WHERE e.estado = 'ACTIVO' AND q.estado = 'ACTIVO' AND c.estado = 'ACTIVO' " + (token != null ? "AND q.token = ? " : "")
                + "ORDER BY e.cod_establecimiento";
        List<Establecimiento> lista = new ArrayList<>();
        try (Connection cn = fuente.obtenerConexion(); PreparedStatement ps = cn.prepareStatement(sql)) {
            if (token != null) {
                ps.setString(1, token);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Establecimiento e = new Establecimiento();
                    e.codigo = rs.getString(1).trim();
                    e.nombre = rs.getString(2);
                    e.cuenta = rs.getString(3).trim();
                    e.moneda = iso(rs.getString(4));
                    e.token = rs.getString(5).trim();
                    lista.add(e);
                }
            }
        }
        return lista;
    }

    /** Moneda ISO de una cuenta activa, o null si no existe o no esta activa. */
    public String monedaDeCuenta(String cuenta) throws SQLException {
        try (Connection cn = fuente.obtenerConexion();
                PreparedStatement ps = cn.prepareStatement("SELECT cod_moneda FROM cuenta WHERE cod_cuenta = ? AND estado = 'ACTIVO'")) {
            ps.setString(1, cuenta);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? iso(rs.getString(1)) : null;
            }
        }
    }

    public Pago pagoPorClave(String clave) throws SQLException {
        try (Connection cn = fuente.obtenerConexion()) {
            return pagoPorClave(cn, clave);
        }
    }

    private static Pago pagoPorClave(Connection cn, String clave) throws SQLException {
        try (PreparedStatement ps = cn.prepareStatement(SELECT_PAGO + "WHERE p.clave_idempotencia = ?")) {
            ps.setString(1, clave);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? leer(rs) : null;
            }
        }
    }

    public List<Pago> historial(String cuenta) throws SQLException {
        boolean filtrar = cuenta != null && !cuenta.isBlank();
        List<Pago> lista = new ArrayList<>();
        try (Connection cn = fuente.obtenerConexion();
                PreparedStatement ps = cn.prepareStatement(SELECT_PAGO + (filtrar ? "WHERE p.cuenta_origen = ? " : "") + "ORDER BY p.id_pago DESC")) {
            if (filtrar) {
                ps.setString(1, cuenta.trim());
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lista.add(leer(rs));
                }
            }
        }
        return lista;
    }

    /**
     * Cobra el pago: debita la cuenta origen, acredita la del establecimiento y guarda el pago, todo o nada.
     * Si la clave de idempotencia ya existe devuelve el pago original (marcado como repetido) sin mover dinero.
     */
    public Pago pagar(Establecimiento est, String origen, BigDecimal importeOrigen, String monedaOrigen, BigDecimal importeDestino,
            BigDecimal tasa, String clave, String empleado) throws SQLException {
        if (origen.equals(est.cuenta)) {
            throw new ReglaNegocio("No se puede pagar a una cuenta del mismo establecimiento.");
        }
        try (Connection cn = fuente.obtenerConexion()) {
            cn.setAutoCommit(false);
            try {
                Pago previo = pagoPorClave(cn, clave);
                if (previo != null) {
                    cn.rollback();
                    if (!previo.cuentaOrigen.equals(origen) || previo.importeDestino.compareTo(importeDestino) != 0) {
                        throw new ReglaNegocio("Esa clave de idempotencia ya se usó con otro pago.");
                    }
                    previo.repetido = true;
                    return previo;
                }
                try (PreparedStatement ps = cn.prepareStatement("SELECT 1 FROM usuario WHERE cod_empleado = ? AND estado = 'ACTIVO'")) {
                    ps.setString(1, empleado);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            throw new ReglaNegocio("El empleado " + empleado + " no existe o no esta activo.");
                        }
                    }
                }
                // Las cuentas se bloquean siempre en el mismo orden (por codigo) para evitar interbloqueos entre pagos cruzados.
                List<Object[]> pasos = new ArrayList<>();
                pasos.add(new Object[] {new EurekaRepositorio.Paso(origen, "009", false, est.cuenta), importeOrigen});
                pasos.add(new Object[] {new EurekaRepositorio.Paso(est.cuenta, "008", true, origen), importeDestino});
                pasos.sort(Comparator.comparing(o -> ((EurekaRepositorio.Paso) o[0]).cuenta()));
                for (Object[] p : pasos) {
                    bancario.aplicar(cn, (EurekaRepositorio.Paso) p[0], (BigDecimal) p[1], empleado);
                }
                LocalDateTime ahora = LocalDateTime.now();
                int id;
                try (PreparedStatement ps = cn.prepareStatement("INSERT INTO pago_qr (clave_idempotencia, token, cod_establecimiento, cuenta_origen, "
                        + "cuenta_destino, importe_origen, moneda_origen, importe_destino, moneda_destino, tasa, cod_empleado, fecha_hora, estado) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'EXITOSO')", Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, clave);
                    ps.setString(2, est.token);
                    ps.setString(3, est.codigo);
                    ps.setString(4, origen);
                    ps.setString(5, est.cuenta);
                    ps.setBigDecimal(6, importeOrigen);
                    ps.setString(7, monedaOrigen);
                    ps.setBigDecimal(8, importeDestino);
                    ps.setString(9, est.moneda);
                    ps.setBigDecimal(10, tasa);
                    ps.setString(11, empleado);
                    ps.setTimestamp(12, Timestamp.valueOf(ahora));
                    ps.executeUpdate();
                    try (ResultSet k = ps.getGeneratedKeys()) {
                        k.next();
                        id = k.getInt(1);
                    }
                }
                cn.commit();
                Pago p = new Pago();
                p.id = id;
                p.fecha = ahora.toString();
                p.establecimiento = est.nombre;
                p.cuentaOrigen = origen;
                p.cuentaDestino = est.cuenta;
                p.importeOrigen = importeOrigen;
                p.monedaOrigen = monedaOrigen;
                p.importeDestino = importeDestino;
                p.monedaDestino = est.moneda;
                p.tasa = limpiar(tasa);
                p.estado = "EXITOSO";
                return p;
            } catch (SQLException | RuntimeException e) {
                cn.rollback();
                throw e;
            }
        }
    }

    /** Quita ceros sobrantes sin usar notacion cientifica (10 y no 1E+1). */
    private static BigDecimal limpiar(BigDecimal valor) {
        BigDecimal v = valor.stripTrailingZeros();
        return v.scale() < 0 ? v.setScale(0) : v;
    }

    private static Pago leer(ResultSet rs) throws SQLException {
        Pago p = new Pago();
        p.id = rs.getInt(1);
        p.fecha = rs.getTimestamp(2).toLocalDateTime().toString();
        p.establecimiento = rs.getString(3);
        p.cuentaOrigen = rs.getString(4).trim();
        p.cuentaDestino = rs.getString(5).trim();
        p.importeOrigen = rs.getBigDecimal(6);
        p.monedaOrigen = rs.getString(7).trim();
        p.importeDestino = rs.getBigDecimal(8);
        p.monedaDestino = rs.getString(9).trim();
        p.tasa = limpiar(rs.getBigDecimal(10));
        p.estado = rs.getString(11);
        return p;
    }
}

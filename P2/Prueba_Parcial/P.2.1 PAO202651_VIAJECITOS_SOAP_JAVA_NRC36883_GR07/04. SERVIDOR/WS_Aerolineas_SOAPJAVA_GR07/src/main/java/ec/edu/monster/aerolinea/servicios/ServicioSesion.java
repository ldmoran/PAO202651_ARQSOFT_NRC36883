package ec.edu.monster.aerolinea.servicios;

import ec.edu.monster.aerolinea.datos.Bd;
import ec.edu.monster.aerolinea.modelos.Modelos.Sesion;
import ec.edu.monster.aerolinea.modelos.ReglaNegocio;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Inicio de sesion, sesiones activas y registro de movimientos. */
public class ServicioSesion {
    private static final Map<String, Sesion> SESIONES = new ConcurrentHashMap<>();

    public Sesion iniciar(String usuario, String contrasena) {
        String u = Reglas.texto(usuario, 30, "el usuario").toLowerCase();
        Reglas.texto(contrasena, 60, "la contrasena");
        Sesion s = Bd.en(c -> {
            int fallos = Bd.uno(c, r -> r.getInt(1),
                    "SELECT COUNT(*) FROM movimiento WHERE usuario=? AND tipo='LOGIN_FALLIDO' AND fecha > NOW() - INTERVAL 5 MINUTE", u);
            if (fallos >= 5) throw new ReglaNegocio("Demasiados intentos fallidos. Espere 5 minutos.");
            Sesion encontrada = Bd.uno(c, r -> {
                Sesion x = new Sesion();
                x.usuario = r.getString("usuario");
                x.nombre = r.getString("nombre");
                x.rol = r.getString("rol");
                return x;
            }, "SELECT * FROM usuario WHERE usuario=? AND estado='ACTIVO' AND clave_hash=SHA2(CONCAT(sal,?),256)", u, contrasena);
            movimiento(c, u, encontrada == null ? "LOGIN_FALLIDO" : "LOGIN", null,
                    encontrada == null ? "Intento de acceso fallido" : "Inicio de sesion", null, null, null);
            return encontrada;
        });
        if (s == null) throw new ReglaNegocio("Usuario o contrasena incorrectos.");
        s.token = UUID.randomUUID().toString();
        SESIONES.put(s.token, s);
        return s;
    }

    public Sesion exigir(String token) {
        Sesion s = token == null ? null : SESIONES.get(token);
        if (s == null) throw new ReglaNegocio("La sesion no es valida. Inicie sesion nuevamente.");
        return s;
    }

    public void cerrar(String token) {
        if (token != null) SESIONES.remove(token);
    }

    static void movimiento(Connection c, String usuario, String tipo, String cliente, String detalle,
                           Object monto, String formaPago, Integer idCompra) throws SQLException {
        Bd.ejecutar(c, "INSERT INTO movimiento (fecha,usuario,tipo,cliente,detalle,monto,forma_pago,id_compra) VALUES (NOW(),?,?,?,?,?,?,?)",
                usuario, tipo, cliente, detalle.length() > 500 ? detalle.substring(0, 500) : detalle, monto, formaPago, idCompra);
    }
}

package ec.edu.monster.eureka;

import ec.edu.monster.eureka.datos.FuenteDatos;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/**
 * Base H2 en memoria (modo MySQL) creada con los MISMOS scripts de la carpeta "03. BDD", asi las
 * pruebas ejercitan el esquema y los datos reales. Los scripts se buscan desde la carpeta del proyecto.
 */
public final class BaseDatosPrueba {

    public static final Clock RELOJ = Clock.fixed(Instant.parse("2026-11-05T12:00:00Z"), ZoneId.of("UTC"));

    private static final Path BDD = Path.of("..", "..", "03. BDD");

    private BaseDatosPrueba() {
    }

    public static FuenteDatos crear(String nombre) throws SQLException {
        return crear(nombre, "02_CrearBaseYTablas.sql", "03_CargaDatos.sql");
    }

    /** Igual que {@link #crear} pero ademas con las tablas y datos del mashup (04_Mashup.sql). */
    public static FuenteDatos crearConMashup(String nombre) throws SQLException {
        return crear(nombre, "02_CrearBaseYTablas.sql", "03_CargaDatos.sql", "04_Mashup.sql");
    }

    private static FuenteDatos crear(String nombre, String... scripts) throws SQLException {
        String url = "jdbc:h2:mem:" + nombre + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        FuenteDatos fuente = () -> DriverManager.getConnection(url, "sa", "");
        try (Connection cn = fuente.obtenerConexion(); Statement st = cn.createStatement()) {
            for (String archivo : scripts) {
                for (String sentencia : sentencias(BDD.resolve(archivo))) {
                    st.execute(sentencia);
                }
            }
        }
        return fuente;
    }

    /** Parte el script en sentencias, sin comentarios ni las lineas propias de MySQL (CREATE DATABASE, USE, SET). */
    static List<String> sentencias(Path script) {
        String texto;
        try {
            texto = Files.readString(script, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("No se encuentra el script " + script.toAbsolutePath().normalize(), e);
        }
        StringBuilder limpio = new StringBuilder();
        for (String linea : texto.split("\\R")) {
            int comentario = linea.indexOf("--");
            limpio.append(comentario >= 0 ? linea.substring(0, comentario) : linea).append('\n');
        }
        List<String> resultado = new ArrayList<>();
        for (String sentencia : limpio.toString().split(";")) {
            String s = sentencia.trim();
            String mayus = s.toUpperCase();
            if (!s.isEmpty() && !mayus.startsWith("CREATE DATABASE") && !mayus.startsWith("USE ") && !mayus.startsWith("SET ")) {
                resultado.add(s);
            }
        }
        return resultado;
    }
}

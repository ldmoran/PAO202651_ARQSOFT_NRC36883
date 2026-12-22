package ec.edu.monster.viajecitos;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Controlador del cliente web: la pagina pide /api/operacion y aqui se consume el Web Service SOAP. */
@WebServlet("/api/*")
public class ApiServlet extends HttpServlet {
    @Override
    protected void doPost(HttpServletRequest pedido, HttpServletResponse respuesta) throws IOException {
        String operacion = pedido.getPathInfo() == null ? "" : pedido.getPathInfo().substring(1);
        String cuerpo = new String(pedido.getInputStream().readNBytes(100_000), StandardCharsets.UTF_8);
        // El servidor se puede fijar al desplegar (-Daerolinea.url) o desde "Servidor (avanzado)"
        String servidor = pedido.getHeader("X-Servidor");
        if (servidor == null || servidor.isBlank()) servidor = System.getProperty("aerolinea.url", "localhost");
        respuesta.setContentType("application/json; charset=utf-8");
        respuesta.getWriter().write(Puente.atender(servidor, operacion, cuerpo));
    }
}

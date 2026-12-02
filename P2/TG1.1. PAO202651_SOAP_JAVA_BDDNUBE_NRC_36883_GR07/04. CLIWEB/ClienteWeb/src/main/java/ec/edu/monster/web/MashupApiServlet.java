package ec.edu.monster.web;

import ec.edu.monster.cliente.EurekaSoap;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Puerta del mashup para el navegador: /mashup/conversion, /mashup/agencias, /mashup/qr/..., /mashup/pagos-qr...
 * Exige sesion iniciada y traduce cada llamada a una operacion SOAP del servidor (ver {@link MashupSoapJson}).
 */
@WebServlet("/mashup/*")
public class MashupApiServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        atender(req, resp, "GET");
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        req.setCharacterEncoding("UTF-8");
        atender(req, resp, "POST");
    }

    private void atender(HttpServletRequest req, HttpServletResponse resp, String metodo) throws IOException {
        String info = req.getPathInfo();
        String ruta = info == null ? "" : info.replaceFirst("^/", "").replaceFirst("/$", "");
        HttpSession sesion = req.getSession(false);
        MashupSoapJson.Respuesta r;
        if (sesion == null || sesion.getAttribute("usuario") == null) {
            r = MashupSoapJson.error(401, "Sesión no iniciada");
        } else if (!MashupSoapJson.esRutaMashup(ruta)) {
            r = MashupSoapJson.error(404, "Recurso no encontrado");
        } else {
            try {
                Map<String, String> parametros = new LinkedHashMap<>();
                req.getParameterMap().forEach((k, v) -> parametros.put(k, v.length > 0 ? v[0] : ""));
                String cuerpo = "POST".equals(metodo) ? new String(req.getInputStream().readAllBytes(), StandardCharsets.UTF_8) : null;
                r = MashupSoapJson.atender(new EurekaSoap((String) sesion.getAttribute("url")), metodo, ruta, parametros, cuerpo);
            } catch (EurekaSoap.ServicioNoDisponible e) {
                r = MashupSoapJson.error(502, e.getMessage());
            }
        }
        resp.setStatus(r.estado());
        resp.setContentType(r.tipo());
        resp.setHeader("Cache-Control", "no-store");
        resp.getOutputStream().write(r.cuerpo());
    }
}

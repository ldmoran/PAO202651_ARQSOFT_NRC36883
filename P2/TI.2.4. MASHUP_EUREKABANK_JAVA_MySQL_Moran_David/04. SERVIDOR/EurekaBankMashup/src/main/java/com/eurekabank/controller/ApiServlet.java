package com.eurekabank.controller;

import com.eurekabank.config.Contenedor;
import com.eurekabank.dto.Vistas.AgenciaVista;
import com.eurekabank.service.NegocioException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Servicios REST propios de EurekaBank (JSON), solo para usuarios con sesion:
 *   GET /api/agencias           agencias ACTIVAS con coordenadas validas (no expone datos administrativos)
 *   GET /api/titular?cuenta=N   nombre corto del titular de una cuenta, para confirmar una transferencia
 * Estan limitados por frecuencia (RateLimitFilter).
 */
@WebServlet("/api/*")
public class ApiServlet extends BaseServlet {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String ruta = request.getPathInfo() == null ? "" : request.getPathInfo();
        response.setHeader("Cache-Control", "no-store");
        switch (ruta) {
            case "/agencias" -> {
                List<Map<String, Object>> salida = new ArrayList<>();
                for (AgenciaVista a : Contenedor.agencias().activas()) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", a.id());
                    m.put("codigo", a.codigo());
                    m.put("nombre", a.nombre());
                    m.put("direccion", a.direccion());
                    m.put("ciudad", a.ciudad());
                    m.put("provincia", a.provincia());
                    m.put("telefono", a.telefono());
                    m.put("correo", a.correo());
                    m.put("latitud", a.latitud());
                    m.put("longitud", a.longitud());
                    m.put("horario", a.horario());
                    m.put("servicios", a.servicios());
                    salida.add(m);
                }
                json(response, HttpServletResponse.SC_OK, JSON.writeValueAsString(salida));
            }
            case "/titular" -> {
                try {
                    String titular = Contenedor.operaciones().titularResumido(request.getParameter("cuenta"));
                    json(response, HttpServletResponse.SC_OK, JSON.writeValueAsString(Map.of("titular", titular)));
                } catch (NegocioException e) {
                    json(response, HttpServletResponse.SC_NOT_FOUND, JSON.writeValueAsString(Map.of("error", e.getMessage())));
                }
            }
            default -> json(response, HttpServletResponse.SC_NOT_FOUND, "{\"error\":\"No existe ese servicio\"}");
        }
    }
}

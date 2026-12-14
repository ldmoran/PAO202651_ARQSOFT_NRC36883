package com.eurekabank.service;

import com.eurekabank.config.JpaUtil;
import com.eurekabank.dto.Vistas.AgenciaVista;
import com.eurekabank.dto.Vistas.SesionUsuario;
import com.eurekabank.model.Agencia;
import com.eurekabank.model.Enums.EstadoAgencia;
import com.eurekabank.repository.Repositorios.Agencias;
import com.eurekabank.util.Validacion;

import java.math.BigDecimal;
import java.util.List;
import java.util.logging.Logger;

/** Agencias del banco para el mapa (parte 3). */
public class AgenciaService {

    private static final Logger LOG = Logger.getLogger(AgenciaService.class.getName());

    /** MAP02, MAP04 y MAP12: solo agencias ACTIVAS y con coordenadas validas; las demas se excluyen y se registra el problema. */
    public List<AgenciaVista> activas() {
        return JpaUtil.lectura(em -> new Agencias(em).activas().stream()
                .filter(a -> {
                    boolean valida = coordenadasValidas(a);
                    if (!valida) {
                        LOG.warning("Agencia " + a.getCodigo() + " excluida del mapa: coordenadas no válidas");
                    }
                    return valida;
                }).map(Mapeo::agencia).toList());
    }

    public List<AgenciaVista> todas() {
        return JpaUtil.lectura(em -> new Agencias(em).todas().stream().map(Mapeo::agencia).toList());
    }

    public AgenciaVista registrar(SesionUsuario admin, String codigo, String nombre, String direccion, String ciudad,
                                  String provincia, String telefono, String correo, String latitud, String longitud,
                                  String horario, String servicios, String ip) {
        String cod = Validacion.codigo(codigo);
        BigDecimal lat = Validacion.coordenada(latitud, "La latitud", -90, 90);
        BigDecimal lon = Validacion.coordenada(longitud, "La longitud", -180, 180);
        if (lat.signum() == 0 && lon.signum() == 0) {
            throw new NegocioException("COORDENADA", "Las coordenadas 0,0 no corresponden a una agencia real.");
        }
        Agencia a = new Agencia();
        a.setCodigo(cod);
        a.setNombre(Validacion.texto(nombre, "Nombre", 3, 100));
        a.setDireccion(Validacion.texto(direccion, "Dirección", 3, 200));
        a.setCiudad(Validacion.texto(ciudad, "Ciudad", 2, 80));
        a.setProvincia(Validacion.texto(provincia, "Provincia", 2, 80));
        a.setTelefono(Validacion.telefonoOpcional(telefono));
        a.setCorreo(Validacion.correoOpcional(correo));
        a.setLatitud(lat);
        a.setLongitud(lon);
        a.setHorario(Validacion.textoOpcional(horario, "Horario", 150));
        a.setServicios(Validacion.textoOpcional(servicios, "Servicios", 500));
        return JpaUtil.transaccion(em -> {
            Agencias repo = new Agencias(em);
            if (repo.existeCodigo(cod)) {
                throw new NegocioException("DUPLICADO", "Ya existe una agencia con ese código.");
            }
            repo.guardar(a);
            OperacionService.auditar(em, admin, "AGENCIA_REGISTRADA", cod + " " + a.getNombre(), ip);
            return Mapeo.agencia(a);
        });
    }

    public void cambiarEstado(SesionUsuario admin, Long id, boolean activa, String ip) {
        JpaUtil.ejecutarEnTransaccion(em -> {
            Agencia a = new Agencias(em).porId(id).orElseThrow(() -> new NegocioException("La agencia no existe."));
            a.setEstado(activa ? EstadoAgencia.ACTIVA : EstadoAgencia.INACTIVA);
            OperacionService.auditar(em, admin, activa ? "AGENCIA_ACTIVADA" : "AGENCIA_DESACTIVADA", a.getCodigo(), ip);
        });
    }

    static boolean coordenadasValidas(Agencia a) {
        if (a.getLatitud() == null || a.getLongitud() == null) {
            return false;
        }
        double lat = a.getLatitud().doubleValue();
        double lon = a.getLongitud().doubleValue();
        return lat >= -90 && lat <= 90 && lon >= -180 && lon <= 180 && !(lat == 0 && lon == 0);
    }
}

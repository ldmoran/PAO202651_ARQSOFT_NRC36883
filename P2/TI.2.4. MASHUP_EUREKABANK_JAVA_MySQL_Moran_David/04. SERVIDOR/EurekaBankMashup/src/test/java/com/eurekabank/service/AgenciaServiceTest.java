package com.eurekabank.service;

import com.eurekabank.config.JpaUtil;
import com.eurekabank.dto.Vistas.AgenciaVista;
import com.eurekabank.dto.Vistas.SesionUsuario;
import com.eurekabank.integration.QRGenerator;
import com.eurekabank.model.Agencia;
import com.eurekabank.model.Cliente;
import com.eurekabank.model.Enums.EstadoAgencia;
import com.eurekabank.model.Enums.Rol;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** MAP02, MAP03, MAP04 y MAP12 (agencias) y utilidades del codigo QR. */
class AgenciaServiceTest extends BaseDatos {

    private final AgenciaService agencias = new AgenciaService();

    private void agencia(String codigo, String lat, String lon, EstadoAgencia estado) {
        JpaUtil.ejecutarEnTransaccion(em -> {
            Agencia a = new Agencia();
            a.setCodigo(codigo);
            a.setNombre("Agencia " + codigo);
            a.setDireccion("Dirección " + codigo);
            a.setCiudad("Quito");
            a.setProvincia("Pichincha");
            a.setLatitud(new BigDecimal(lat));
            a.setLongitud(new BigDecimal(lon));
            a.setEstado(estado);
            em.persist(a);
        });
    }

    private SesionUsuario admin() {
        Cliente c = cliente("1700000003", "Jefe");
        return sesion(c, Rol.ADMIN);
    }

    @Test
    void map02_soloSeDevuelvenAgenciasActivas() {
        agencia("A1", "-0.22", "-78.51", EstadoAgencia.ACTIVA);
        agencia("A2", "-0.15", "-78.48", EstadoAgencia.ACTIVA);
        agencia("A3", "-2.90", "-79.00", EstadoAgencia.INACTIVA);
        List<AgenciaVista> lista = agencias.activas();
        assertEquals(2, lista.size());
        assertTrue(lista.stream().noneMatch(a -> a.codigo().equals("A3")), "MAP04: la inactiva no aparece");
    }

    @Test
    void map12_unaAgenciaSinCoordenadasValidasSeExcluye() {
        agencia("OK", "-0.22", "-78.51", EstadoAgencia.ACTIVA);
        agencia("CERO", "0", "0", EstadoAgencia.ACTIVA);
        agencia("FUERA", "95", "-78.51", EstadoAgencia.ACTIVA);
        assertEquals(List.of("OK"), agencias.activas().stream().map(AgenciaVista::codigo).toList());
    }

    @Test
    void map03_unaAgenciaNuevaApareceEnLaSiguienteConsulta() {
        assertEquals(0, agencias.activas().size());
        agencias.registrar(admin(), "age010", "Agencia Nueva", "Calle 1", "Quito", "Pichincha", "022345678", "nueva@eurekabank.com",
                "-0.18065", "-78.46783", "Lunes a viernes", "Cajeros", "ip");
        List<AgenciaVista> lista = agencias.activas();
        assertEquals(1, lista.size());
        assertEquals("AGE010", lista.get(0).codigo());
    }

    @Test
    void registrarValidaCoordenadasCodigoDuplicadoYPermisos() {
        SesionUsuario a = admin();
        assertThrows(NegocioException.class, () -> agencias.registrar(a, "X1", "Nombre", "Dir", "Quito", "Pichincha", null, null, "abc", "-78", null, null, "ip"));
        assertThrows(NegocioException.class, () -> agencias.registrar(a, "X1", "Nombre", "Dir", "Quito", "Pichincha", null, null, "-91", "-78", null, null, "ip"));
        assertThrows(NegocioException.class, () -> agencias.registrar(a, "X1", "Nombre", "Dir", "Quito", "Pichincha", null, null, "0", "0", null, null, "ip"));
        agencias.registrar(a, "X1", "Nombre", "Dir", "Quito", "Pichincha", null, null, "-0.2", "-78.5", null, null, "ip");
        assertThrows(NegocioException.class, () -> agencias.registrar(a, "x1", "Otra", "Dir", "Quito", "Pichincha", null, null, "-0.3", "-78.6", null, null, "ip"));
    }

    @Test
    void cambiarEstadoDeUnaAgencia() {
        agencia("A1", "-0.22", "-78.51", EstadoAgencia.ACTIVA);
        Long id = agencias.todas().get(0).id();
        SesionUsuario jefe = admin();
        agencias.cambiarEstado(jefe, id, false, "ip");
        assertEquals(0, agencias.activas().size());
        agencias.cambiarEstado(jefe, id, true, "ip");
        assertEquals(1, agencias.activas().size());
    }

    // ------------------------------------------------------------------------------------------------ QR
    @Test
    void elContenidoDelQrSoloLlevaUnTokenAleatorio() {
        String token = "a3f15d8e-9a21-4e72-8d51-3c7f6b2a91d0";
        assertEquals("EUREKABANK|PAY|" + token, QRGenerator.contenidoPara(token));
        assertEquals(Optional.of(token), QRGenerator.extraerToken("EUREKABANK|PAY|" + token.toUpperCase()));
        assertEquals(Optional.of(token), QRGenerator.extraerToken("  " + token + " "));
        assertEquals(Optional.empty(), QRGenerator.extraerToken("EUREKABANK|PAY|no-es-un-uuid"));
        assertEquals(Optional.empty(), QRGenerator.extraerToken("OTROBANCO|PAY|" + token));
    }

    @Test
    void laImagenQrEsUnPngValido() {
        byte[] png = QRGenerator.png(QRGenerator.contenidoPara("a3f15d8e-9a21-4e72-8d51-3c7f6b2a91d0"), 300);
        assertTrue(png.length > 200);
        assertEquals((byte) 0x89, png[0]);
        assertEquals('P', png[1]);
        assertEquals('N', png[2]);
        assertEquals('G', png[3]);
        assertFalse(png.length > 100_000);
    }
}

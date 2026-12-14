package com.eurekabank.service;

import com.eurekabank.dto.Vistas.AgenciaVista;
import com.eurekabank.dto.Vistas.CuentaVista;
import com.eurekabank.dto.Vistas.MovimientoVista;
import com.eurekabank.dto.Vistas.PagoVista;
import com.eurekabank.model.Agencia;
import com.eurekabank.model.Cuenta;
import com.eurekabank.model.Movimiento;
import com.eurekabank.model.Pago;

/** Convierte entidades JPA en objetos de vista (DTO). */
public final class Mapeo {

    private Mapeo() {
    }

    public static CuentaVista cuenta(Cuenta c) {
        return new CuentaVista(c.getId(), c.getNumeroCuenta(), c.getTipo(), c.getSaldo(), c.getMoneda(),
                c.getEstado().name(), c.getCliente().getNombreCompleto());
    }

    public static MovimientoVista movimiento(Movimiento m) {
        return new MovimientoVista(m.getId(), m.getFecha(), m.getTipo().name(), m.getTipo().getEtiqueta(),
                m.getTipo().isCredito(), m.getValor(), m.getSaldoResultante(), m.getDescripcion(),
                m.getCuenta().getNumeroCuenta());
    }

    public static PagoVista pago(Pago p) {
        return new PagoVista(p.getId(), p.getReferencia(),
                p.getFechaPago() != null ? p.getFechaPago() : p.getFechaCreacion(),
                p.getCliente().getNombreCompleto(), p.getEstablecimiento().getNombre(), p.getEstablecimiento().getRuc(),
                p.getCuentaOrigen().getNumeroCuenta(), p.getImporte(), p.getMoneda(), p.getEstado().name(),
                p.getFechaAnulacion(), p.getMotivoAnulacion());
    }

    public static AgenciaVista agencia(Agencia a) {
        return new AgenciaVista(a.getId(), a.getCodigo(), a.getNombre(), a.getDireccion(), a.getCiudad(),
                a.getProvincia(), a.getTelefono(), a.getCorreo(), a.getLatitud().doubleValue(),
                a.getLongitud().doubleValue(), a.getHorario(), a.getServicios(), a.getEstado().name());
    }
}

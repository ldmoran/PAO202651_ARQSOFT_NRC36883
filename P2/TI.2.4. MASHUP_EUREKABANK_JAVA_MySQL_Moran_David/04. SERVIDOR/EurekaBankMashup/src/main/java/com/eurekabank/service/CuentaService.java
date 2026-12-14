package com.eurekabank.service;

import com.eurekabank.config.JpaUtil;
import com.eurekabank.dto.Vistas.CuentaVista;
import com.eurekabank.dto.Vistas.MovimientoVista;
import com.eurekabank.dto.Vistas.Pagina;
import com.eurekabank.model.Cliente;
import com.eurekabank.model.Cuenta;
import com.eurekabank.model.Enums;
import com.eurekabank.repository.Repositorios.Clientes;
import com.eurekabank.repository.Repositorios.Cuentas;
import com.eurekabank.repository.Repositorios.Movimientos;

import java.util.List;

/** Consultas del cliente autenticado: sus datos, cuentas, saldos y movimientos (RF02 a RF05, RF10). */
public class CuentaService {

    public static final int TAMANO_PAGINA = 15;
    static final String NO_ES_SUYA = "La cuenta no existe o no le pertenece.";

    public Cliente datosCliente(Long idCliente) {
        return JpaUtil.lectura(em -> new Clientes(em).porId(idCliente)
                .orElseThrow(() -> new NegocioException("El cliente no existe.")));
    }

    public List<CuentaVista> cuentasDe(Long idCliente) {
        return JpaUtil.lectura(em -> new Cuentas(em).porCliente(idCliente).stream().map(Mapeo::cuenta).toList());
    }

    /** Solo devuelve la cuenta si pertenece al cliente autenticado (si no, el mensaje no revela si existe). */
    public CuentaVista cuentaDe(Long idCliente, Long idCuenta) {
        return JpaUtil.lectura(em -> {
            Cuenta c = new Cuentas(em).porId(idCuenta).orElseThrow(() -> new NegocioException("CUENTA", NO_ES_SUYA));
            if (!c.getCliente().getId().equals(idCliente)) {
                throw new NegocioException("CUENTA", NO_ES_SUYA);
            }
            return Mapeo.cuenta(c);
        });
    }

    public Pagina<MovimientoVista> movimientos(Long idCliente, Long idCuenta, Enums.TipoMovimiento tipo, int pagina) {
        return JpaUtil.lectura(em -> {
            Cuenta c = new Cuentas(em).porId(idCuenta).orElseThrow(() -> new NegocioException("CUENTA", NO_ES_SUYA));
            if (!c.getCliente().getId().equals(idCliente)) {
                throw new NegocioException("CUENTA", NO_ES_SUYA);
            }
            Movimientos repo = new Movimientos(em);
            long total = repo.contar(idCuenta, tipo);
            int totalPaginas = (int) Math.max(1, Math.ceil(total / (double) TAMANO_PAGINA));
            int actual = Math.min(Math.max(1, pagina), totalPaginas);
            List<MovimientoVista> items = repo.pagina(idCuenta, tipo, (actual - 1) * TAMANO_PAGINA, TAMANO_PAGINA)
                    .stream().map(Mapeo::movimiento).toList();
            return new Pagina<>(items, actual, totalPaginas, total);
        });
    }

    public List<MovimientoVista> recientes(Long idCliente, int cantidad) {
        return JpaUtil.lectura(em -> new Movimientos(em).recientesDelCliente(idCliente, cantidad)
                .stream().map(Mapeo::movimiento).toList());
    }
}

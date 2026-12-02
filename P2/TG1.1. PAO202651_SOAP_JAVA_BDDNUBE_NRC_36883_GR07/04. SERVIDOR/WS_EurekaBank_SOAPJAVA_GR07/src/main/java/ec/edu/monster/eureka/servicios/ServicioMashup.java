package ec.edu.monster.eureka.servicios;

import ec.edu.monster.eureka.repositorios.MashupRepositorio;
import ec.edu.monster.eureka.integracion.ProveedorTasas;
import ec.edu.monster.eureka.integracion.ProveedorTasas.Tasa;
import ec.edu.monster.eureka.integracion.ProveedorTasas.TasaNoDisponibleException;
import ec.edu.monster.eureka.integracion.QrGenerador;
import ec.edu.monster.eureka.modelos.Mashup.Agencia;
import ec.edu.monster.eureka.modelos.Mashup.Conversion;
import ec.edu.monster.eureka.modelos.Mashup.Establecimiento;
import ec.edu.monster.eureka.modelos.Mashup.Moneda;
import ec.edu.monster.eureka.modelos.Mashup.Pago;
import ec.edu.monster.eureka.modelos.Mashup.ResultadoPago;
import ec.edu.monster.eureka.repositorios.EurekaRepositorio.ReglaNegocio;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.util.List;
import java.util.regex.Pattern;

/** Reglas del mashup: conversion de moneda (Frankfurter), pago con QR y consulta de agencias. */
public class ServicioMashup {

    /** Monedas que ofrece la pantalla de conversion (las de las cuentas mas las de uso comun). */
    public static final List<Moneda> MONEDAS = List.of(
            new Moneda("USD", "Dólar estadounidense"), new Moneda("PEN", "Sol peruano"), new Moneda("EUR", "Euro"),
            new Moneda("GBP", "Libra esterlina"), new Moneda("COP", "Peso colombiano"), new Moneda("MXN", "Peso mexicano"),
            new Moneda("CAD", "Dólar canadiense"), new Moneda("CHF", "Franco suizo"), new Moneda("JPY", "Yen japonés"),
            new Moneda("BRL", "Real brasileño"), new Moneda("CLP", "Peso chileno"), new Moneda("ARS", "Peso argentino"));

    private static final BigDecimal MAXIMO = new BigDecimal("1000000");
    private static final Pattern CLAVE = Pattern.compile("[A-Za-z0-9_-]{8,64}");

    private final MashupRepositorio repo;
    private final ProveedorTasas tasas;
    private final String empleado;

    public ServicioMashup(MashupRepositorio repo, ProveedorTasas tasas) {
        this(repo, tasas, ServicioEureka.EMPLEADO_POR_DEFECTO);
    }

    public ServicioMashup(MashupRepositorio repo, ProveedorTasas tasas, String empleado) {
        this.repo = repo;
        this.tasas = tasas;
        this.empleado = empleado;
    }

    /** Convierte un monto. Lanza ReglaNegocio si los datos no sirven o TasaNoDisponibleException si no hay tasa. */
    public Conversion convertir(String de, String a, BigDecimal monto) {
        String origen = moneda(de);
        String destino = moneda(a);
        if (monto == null || monto.signum() <= 0 || monto.compareTo(MAXIMO) > 0) {
            throw new ReglaNegocio("El monto debe ser mayor a 0 y no superar 1 000 000.");
        }
        Tasa t = tasas.obtener(origen, destino);
        Conversion c = new Conversion();
        c.de = origen;
        c.a = destino;
        c.monto = monto.setScale(2, RoundingMode.HALF_UP);
        c.tasa = t.valor();
        c.resultado = c.monto.multiply(t.valor()).setScale(2, RoundingMode.HALF_UP);
        c.fecha = t.fecha();
        c.obsoleta = t.obsoleta();
        return c;
    }

    public List<Agencia> agencias() throws SQLException {
        return repo.agencias();
    }

    public List<Establecimiento> establecimientos() throws SQLException {
        return repo.establecimientos(null);
    }

    /** Establecimiento dueno de un QR vigente, o null si el QR no existe o fue anulado. */
    public Establecimiento identificar(String token) throws SQLException {
        if (!QrGenerador.esToken(token)) {
            return null;
        }
        List<Establecimiento> lista = repo.establecimientos(token.toLowerCase());
        return lista.isEmpty() ? null : lista.get(0);
    }

    public List<Pago> historial(String cuenta) throws SQLException {
        return repo.historial(cuenta);
    }

    /**
     * Paga un QR. "monto" es lo que recibe el establecimiento (en la moneda de su cuenta); si la cuenta del cliente
     * esta en otra moneda se debita el equivalente segun la tasa del momento. Reintentar con la misma clave no cobra dos veces.
     */
    public ResultadoPago pagar(String token, String cuentaOrigen, BigDecimal monto, String clave) {
        if (cuentaOrigen == null || cuentaOrigen.isBlank()) {
            return ResultadoPago.error(400, "Cuenta origen es requerida");
        }
        if (monto == null || monto.signum() <= 0 || monto.compareTo(MAXIMO) > 0) {
            return ResultadoPago.error(400, "El monto debe ser mayor a 0 y no superar 1 000 000");
        }
        if (clave == null || !CLAVE.matcher(clave).matches()) {
            return ResultadoPago.error(400, "La clave de idempotencia es obligatoria (8 a 64 letras, números, guion o guion bajo)");
        }
        BigDecimal importeDestino = monto.setScale(2, RoundingMode.HALF_UP);
        if (importeDestino.signum() <= 0) {
            return ResultadoPago.error(400, "El monto debe ser mayor a 0");
        }
        String origen = cuentaOrigen.trim();
        try {
            Pago previo = repo.pagoPorClave(clave);
            if (previo != null && previo.cuentaOrigen.equals(origen) && previo.importeDestino.compareTo(importeDestino) == 0) {
                previo.repetido = true;
                return ResultadoPago.exito(previo);
            }
            Establecimiento est = identificar(token);
            if (est == null) {
                return ResultadoPago.error(422, "El código QR no es válido o ya no está vigente");
            }
            String monedaOrigen = repo.monedaDeCuenta(origen);
            if (monedaOrigen == null) {
                return ResultadoPago.error(422, "La cuenta " + origen + " no existe o no esta activa.");
            }
            BigDecimal tasa = BigDecimal.ONE;
            BigDecimal importeOrigen = importeDestino;
            if (!monedaOrigen.equals(est.moneda)) {
                // valor = unidades de la moneda del establecimiento por 1 de la moneda del cliente
                tasa = tasas.obtener(monedaOrigen, est.moneda).valor();
                importeOrigen = importeDestino.divide(tasa, 2, RoundingMode.HALF_UP);
                if (importeOrigen.signum() <= 0) {
                    importeOrigen = new BigDecimal("0.01");
                }
            }
            return ResultadoPago.exito(repo.pagar(est, origen, importeOrigen, monedaOrigen, importeDestino, tasa, clave, empleado));
        } catch (ReglaNegocio e) {
            return ResultadoPago.error(422, e.getMessage());
        } catch (TasaNoDisponibleException e) {
            return ResultadoPago.error(503, e.getMessage());
        } catch (SQLException | RuntimeException e) {
            return ResultadoPago.error(500, "Error interno del servidor");
        }
    }

    private static String moneda(String codigo) {
        String c = codigo == null ? "" : codigo.trim().toUpperCase();
        for (Moneda m : MONEDAS) {
            if (m.codigo.equals(c)) {
                return c;
            }
        }
        throw new ReglaNegocio("Moneda no permitida: " + codigo);
    }
}

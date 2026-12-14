package com.eurekabank.util;

import com.eurekabank.config.AppConfig;
import com.eurekabank.service.NegocioException;
import jakarta.servlet.http.HttpServletRequest;

import java.math.BigDecimal;
import java.util.regex.Pattern;

/** Validacion de TODO dato que llega del navegador. El servidor nunca confia en lo que valida el formulario. */
public final class Validacion {

    private static final Pattern IMPORTE = Pattern.compile("^\\d{1,12}([.,]\\d{1,2})?$");
    private static final Pattern NUMERO_CUENTA = Pattern.compile("^\\d{6,30}$");
    private static final Pattern MONEDA = Pattern.compile("^[A-Z]{3}$");
    private static final Pattern CORREO = Pattern.compile("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$");
    private static final Pattern IDENTIFICACION = Pattern.compile("^[A-Za-z0-9]{5,20}$");
    private static final Pattern TELEFONO = Pattern.compile("^[0-9+ ()\\-]{7,20}$");
    private static final Pattern USUARIO = Pattern.compile("^[A-Za-z0-9._\\-]{4,50}$");
    private static final Pattern CODIGO = Pattern.compile("^[A-Za-z0-9_\\-]{2,15}$");

    private Validacion() {
    }

    /** Importe monetario: positivo, hasta 2 decimales y por debajo del limite de operacion. */
    public static BigDecimal importe(String texto) {
        if (texto == null || !IMPORTE.matcher(texto.trim()).matches()) {
            throw new NegocioException("IMPORTE", "Ingrese un importe válido: solo números, mayor que cero y con hasta 2 decimales.");
        }
        BigDecimal valor = new BigDecimal(texto.trim().replace(',', '.')).setScale(2);
        return validarImporte(valor);
    }

    public static BigDecimal validarImporte(BigDecimal valor) {
        if (valor == null || valor.signum() <= 0) {
            throw new NegocioException("IMPORTE", "El importe debe ser mayor que cero.");
        }
        if (valor.scale() > 2) {
            throw new NegocioException("IMPORTE", "El importe admite como máximo 2 decimales.");
        }
        if (valor.compareTo(AppConfig.limiteOperacion()) > 0) {
            throw new NegocioException("IMPORTE", "El importe supera el límite por operación (USD " + AppConfig.limiteOperacion().toPlainString() + ").");
        }
        return valor.setScale(2);
    }

    public static String numeroCuenta(String texto) {
        String limpio = texto == null ? "" : texto.trim();
        if (!NUMERO_CUENTA.matcher(limpio).matches()) {
            throw new NegocioException("CUENTA", "Ingrese un número de cuenta válido (solo dígitos).");
        }
        return limpio;
    }

    public static String moneda(String texto) {
        String limpio = texto == null ? "" : texto.trim().toUpperCase();
        if (!MONEDA.matcher(limpio).matches()) {
            throw new NegocioException("MONEDA", "Seleccione una moneda válida.");
        }
        return limpio;
    }

    public static Long id(String texto, String campo) {
        try {
            long v = Long.parseLong(texto == null ? "" : texto.trim());
            if (v <= 0) {
                throw new NumberFormatException();
            }
            return v;
        } catch (NumberFormatException e) {
            throw new NegocioException("ID", "El dato «" + campo + "» no es válido.");
        }
    }

    /** Texto obligatorio con largo acotado; elimina caracteres de control. */
    public static String texto(String valor, String campo, int min, int max) {
        String limpio = valor == null ? "" : valor.replaceAll("\\p{Cntrl}", " ").trim().replaceAll("\\s{2,}", " ");
        if (limpio.length() < min || limpio.length() > max) {
            throw new NegocioException("TEXTO", "«" + campo + "» debe tener entre " + min + " y " + max + " caracteres.");
        }
        return limpio;
    }

    /** Texto opcional: vacio se guarda como null. */
    public static String textoOpcional(String valor, String campo, int max) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        return texto(valor, campo, 1, max);
    }

    public static String correo(String valor) {
        String limpio = texto(valor, "Correo", 5, 120).toLowerCase();
        if (!CORREO.matcher(limpio).matches()) {
            throw new NegocioException("CORREO", "Ingrese un correo electrónico válido.");
        }
        return limpio;
    }

    public static String correoOpcional(String valor) {
        return (valor == null || valor.isBlank()) ? null : correo(valor);
    }

    public static String identificacion(String valor, String campo) {
        String limpio = texto(valor, campo, 5, 20);
        if (!IDENTIFICACION.matcher(limpio).matches()) {
            throw new NegocioException("IDENTIFICACION", "«" + campo + "» solo admite letras y números (5 a 20 caracteres).");
        }
        return limpio;
    }

    public static String telefonoOpcional(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        String limpio = valor.trim();
        if (!TELEFONO.matcher(limpio).matches()) {
            throw new NegocioException("TELEFONO", "El teléfono solo admite números, espacios, +, - y paréntesis (7 a 20 caracteres).");
        }
        return limpio;
    }

    public static String usuario(String valor) {
        String limpio = valor == null ? "" : valor.trim();
        if (!USUARIO.matcher(limpio).matches()) {
            throw new NegocioException("USUARIO", "El usuario debe tener entre 4 y 50 caracteres: letras, números, punto, guion o guion bajo.");
        }
        return limpio;
    }

    public static String codigo(String valor) {
        String limpio = valor == null ? "" : valor.trim().toUpperCase();
        if (!CODIGO.matcher(limpio).matches()) {
            throw new NegocioException("CODIGO", "El código debe tener entre 2 y 15 caracteres: letras, números, guion o guion bajo.");
        }
        return limpio;
    }

    /** Latitud (-90..90) o longitud (-180..180) con hasta 7 decimales. */
    public static BigDecimal coordenada(String valor, String campo, double min, double max) {
        try {
            BigDecimal v = new BigDecimal(valor == null ? "" : valor.trim().replace(',', '.'));
            if (v.doubleValue() < min || v.doubleValue() > max) {
                throw new NumberFormatException();
            }
            return v.setScale(7, java.math.RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            throw new NegocioException("COORDENADA", campo + " no es válida (debe estar entre " + min + " y " + max + ").");
        }
    }

    /** IP del cliente para auditoria (primera de X-Forwarded-For si hay un proxy; limitada a 45 caracteres). */
    public static String ip(HttpServletRequest request) {
        String reenviada = request.getHeader("X-Forwarded-For");
        String ip = (reenviada != null && !reenviada.isBlank()) ? reenviada.split(",")[0].trim() : request.getRemoteAddr();
        return ip == null ? "?" : (ip.length() > 45 ? ip.substring(0, 45) : ip);
    }
}

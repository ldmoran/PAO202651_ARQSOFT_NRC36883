package com.eurekabank.util;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Formatos para las vistas (se usan desde JSP como funciones eb:...). Locale de Ecuador: 2.700,00 y 24/11/2026. */
public final class Formato {

    private static final Locale ECUADOR = Locale.forLanguageTag("es-EC");
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", ECUADOR);
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy", ECUADOR);

    private Formato() {
    }

    /** 2700 -> "2.700,00". */
    public static String numero(BigDecimal valor) {
        if (valor == null) {
            return "—";
        }
        NumberFormat nf = NumberFormat.getNumberInstance(ECUADOR);
        nf.setMinimumFractionDigits(2);
        nf.setMaximumFractionDigits(2);
        return nf.format(valor);
    }

    /** "USD 2.700,00". */
    public static String dinero(BigDecimal valor, String moneda) {
        return valor == null ? "—" : (moneda == null ? "" : moneda + " ") + numero(valor);
    }

    /** Tasa de cambio con hasta 6 decimales: 0,916530. */
    public static String tasa(BigDecimal tasa) {
        if (tasa == null) {
            return "—";
        }
        NumberFormat nf = NumberFormat.getNumberInstance(ECUADOR);
        nf.setMinimumFractionDigits(2);
        nf.setMaximumFractionDigits(6);
        return nf.format(tasa);
    }

    public static String fechaHora(LocalDateTime fecha) {
        return fecha == null ? "—" : FECHA_HORA.format(fecha);
    }

    public static String fecha(LocalDate fecha) {
        return fecha == null ? "—" : FECHA.format(fecha);
    }

    public static String fechaDeHora(LocalDateTime fecha) {
        return fecha == null ? "—" : FECHA.format(fecha);
    }

    /** Valor para un atributo HTML data-*, ya escapado. */
    public static String atributo(Object valor) {
        if (valor == null) {
            return "";
        }
        return valor.toString().replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }

    public static String iniciales(String nombre) {
        if (nombre == null || nombre.isBlank()) {
            return "?";
        }
        String[] partes = nombre.trim().split("\\s+");
        String a = partes[0].substring(0, 1);
        String b = partes.length > 1 ? partes[partes.length - 1].substring(0, 1) : "";
        return (a + b).toUpperCase(ECUADOR);
    }
}

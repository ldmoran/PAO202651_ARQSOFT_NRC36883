package com.eurekabank.integration;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Genera la imagen QR de un establecimiento y lee el token que contiene.
 * Formato del contenido: {@code EUREKABANK|PAY|<uuid>}. Solo viaja un identificador aleatorio.
 */
public final class QRGenerator {

    public static final String PREFIJO = "EUREKABANK|PAY|";
    private static final Pattern CONTENIDO = Pattern.compile(
            "^(?:EUREKABANK\\|PAY\\|)?([0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12})$");

    private QRGenerator() {
    }

    public static String contenidoPara(String token) {
        return PREFIJO + token;
    }

    /** Extrae el token de lo que se leyo o escribio (acepta el contenido completo o solo el UUID). */
    public static Optional<String> extraerToken(String contenido) {
        if (contenido == null) {
            return Optional.empty();
        }
        Matcher m = CONTENIDO.matcher(contenido.trim());
        return m.matches() ? Optional.of(m.group(1).toLowerCase()) : Optional.empty();
    }

    /** Imagen PNG cuadrada del QR (corregida contra errores nivel M). */
    public static byte[] png(String contenido, int lado) {
        try {
            Map<EncodeHintType, Object> pistas = Map.of(
                    EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M,
                    EncodeHintType.CHARACTER_SET, "UTF-8",
                    EncodeHintType.MARGIN, 2);
            BitMatrix matriz = new QRCodeWriter().encode(contenido, BarcodeFormat.QR_CODE, lado, lado, pistas);
            ByteArrayOutputStream salida = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matriz, "PNG", salida);
            return salida.toByteArray();
        } catch (WriterException | IOException e) {
            throw new IllegalStateException("No se pudo generar el código QR", e);
        }
    }
}

package ec.edu.monster.eureka.integracion;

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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Formato del contenido del QR (EUREKABANK|PAY|token) y generacion de su imagen PNG. */
public final class QrGenerador {

    public static final String PREFIJO = "EUREKABANK|PAY|";
    private static final Pattern TOKEN = Pattern.compile("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");
    private static final Pattern CONTENIDO = Pattern.compile("^EUREKABANK\\|PAY\\|(" + TOKEN.pattern() + ")$");

    private QrGenerador() {
    }

    public static boolean esToken(String texto) {
        return texto != null && TOKEN.matcher(texto).matches();
    }

    public static String contenidoPara(String token) {
        return PREFIJO + token;
    }

    /** Devuelve el token si el texto leido del QR tiene el formato de EurekaBank; si no, null. */
    public static String extraerToken(String contenido) {
        if (contenido == null) {
            return null;
        }
        Matcher m = CONTENIDO.matcher(contenido.trim());
        return m.matches() ? m.group(1).toLowerCase() : null;
    }

    public static byte[] png(String contenido, int lado) {
        try {
            BitMatrix matriz = new QRCodeWriter().encode(contenido, BarcodeFormat.QR_CODE, lado, lado,
                    Map.of(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M, EncodeHintType.MARGIN, 2));
            ByteArrayOutputStream salida = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matriz, "PNG", salida);
            return salida.toByteArray();
        } catch (WriterException | IOException e) {
            throw new IllegalStateException("No se pudo generar el codigo QR", e);
        }
    }
}

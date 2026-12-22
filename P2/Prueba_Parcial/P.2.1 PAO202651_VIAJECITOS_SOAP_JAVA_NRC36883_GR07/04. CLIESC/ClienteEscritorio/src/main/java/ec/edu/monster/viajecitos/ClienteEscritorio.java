package ec.edu.monster.viajecitos;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import javafx.application.Platform;
import javafx.embed.swing.JFXPanel;
import javafx.scene.Scene;
import javafx.scene.web.WebView;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;

/**
 * Cliente de escritorio: ventana Swing con un WebView. Un servidor local (solo 127.0.0.1) entrega las
 * pantallas y pasa las llamadas al cliente SOAP. No incluye mashups.
 */
public class ClienteEscritorio {
    public static void main(String[] args) throws IOException {
        String servidor = args.length > 0 ? args[0] : System.getProperty("aerolinea.url", "localhost");
        HttpServer local = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        local.createContext("/", x -> {
            String ruta = x.getRequestURI().getPath();
            byte[] cuerpo;
            int estado = 200;
            if (ruta.startsWith("/api/") && x.getRequestMethod().equals("POST")) {
                String enviado = x.getRequestHeaders().getFirst("X-Servidor");
                String json = new String(x.getRequestBody().readNBytes(100_000), StandardCharsets.UTF_8);
                cuerpo = Puente.atender(enviado == null || enviado.isBlank() ? servidor : enviado, ruta.substring(5), json)
                        .getBytes(StandardCharsets.UTF_8);
                x.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
            } else {
                String recurso = "/web" + (ruta.equals("/") ? "/index.html" : ruta);
                try (InputStream in = recurso.contains("..") ? null : ClienteEscritorio.class.getResourceAsStream(recurso)) {
                    estado = in == null ? 404 : 200;
                    cuerpo = in == null ? new byte[0] : in.readAllBytes();
                }
                x.getResponseHeaders().set("Content-Type", ruta.endsWith(".css") ? "text/css"
                        : ruta.endsWith(".js") ? "application/javascript" : ruta.endsWith(".jpg") ? "image/jpeg" : "text/html; charset=utf-8");
            }
            x.sendResponseHeaders(estado, cuerpo.length == 0 ? -1 : cuerpo.length);
            if (cuerpo.length > 0) x.getResponseBody().write(cuerpo);
            x.close();
        });
        local.setExecutor(Executors.newFixedThreadPool(4));
        local.start();
        String inicio = "http://127.0.0.1:" + local.getAddress().getPort() + "/index.html?canal=escritorio";

        SwingUtilities.invokeLater(() -> {
            JFrame ventana = new JFrame("Viajecitos SA - Escritorio");
            JFXPanel panel = new JFXPanel();
            ventana.add(panel);
            ventana.setSize(1200, 800);
            ventana.setLocationRelativeTo(null);
            ventana.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
            ventana.setVisible(true);
            Platform.runLater(() -> {
                WebView vista = new WebView();
                vista.getEngine().setConfirmHandler(texto ->
                        JOptionPane.showConfirmDialog(null, texto, "Confirmar", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION);
                vista.getEngine().load(inicio);
                panel.setScene(new Scene(vista));
            });
        });
    }
}

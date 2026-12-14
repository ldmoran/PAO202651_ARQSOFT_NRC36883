package ec.edu.monster.eurekabank.movil.vista;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.GeolocationPermissions;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import androidx.webkit.WebViewAssetLoader;
import ec.edu.monster.eurekabank.movil.controlador.ControladorMovil;
import ec.edu.monster.eurekabank.movil.controlador.MashupSoapJson;
import ec.edu.monster.eurekabank.movil.modelo.EurekaSoap;

/**
 * Mashup de EurekaBank en el celular: conversion de moneda (Frankfurter), pago con QR y agencias en mapa (OpenStreetMap + OSRM).
 * Es un WebView con la misma interfaz (mashup.js) que el cliente web; sus llamadas salen por el puente EurekaNative, que las
 * traduce a operaciones SOAP del servidor. La interfaz se sirve desde https://appassets.androidplatform.net (sitio seguro,
 * necesario para la camara y la ubicacion).
 */
public class MashupActivity extends Activity {

    public static final String EXTRA_SECCION = "seccion";
    private static final int PERMISO_CAMARA = 21;
    private static final int PERMISO_UBICACION = 22;
    private static final int ARCHIVO = 23;

    private WebView vista;
    private EurekaSoap soap;
    private PermissionRequest pedidoCamara;
    private GeolocationPermissions.Callback pedidoUbicacion;
    private String origenUbicacion;
    private ValueCallback<Uri[]> selectorArchivo;

    public class Puente {
        @JavascriptInterface
        public void llamar(final String id, final String metodo, final String ruta, final String cuerpo) {
            Thread t = new Thread(() -> {
                MashupSoapJson.Respuesta r = MashupSoapJson.atender(soap, metodo, ruta, cuerpo);
                final String js = "window.__eurekaResp('" + id + "'," + r.estado + "," + literal(r.json) + ")";
                vista.post(() -> vista.evaluateJavascript(js, null));
            }, "mashup-eureka");
            t.setDaemon(true);
            t.start();
        }

        @JavascriptInterface
        public void cerrar() {
            runOnUiThread(MashupActivity.this::finish);
        }
    }

    static String literal(String texto) {
        StringBuilder sb = new StringBuilder("\"");
        for (char c : texto.toCharArray()) {
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case ' ': sb.append("\\u2028"); break;
                case ' ': sb.append("\\u2029"); break;
                default: sb.append(c);
            }
        }
        return sb.append('"').toString();
    }

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        soap = new EurekaSoap(new ControladorMovil(this).url());
        String seccion = getIntent().getStringExtra(EXTRA_SECCION);
        if (!"conversion".equals(seccion) && !"agencias".equals(seccion)) {
            seccion = "pago";
        }
        vista = new WebView(this);
        vista.setBackgroundColor(Color.parseColor("#F3F6FA"));
        WebSettings s = vista.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setGeolocationEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);

        final WebViewAssetLoader cargador = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
                .build();
        vista.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest pedido) {
                return cargador.shouldInterceptRequest(pedido.getUrl());
            }
        });
        vista.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(final PermissionRequest pedido) {
                runOnUiThread(() -> {
                    if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                        pedido.grant(pedido.getResources());
                    } else {
                        pedidoCamara = pedido;
                        requestPermissions(new String[] {Manifest.permission.CAMERA}, PERMISO_CAMARA);
                    }
                });
            }

            @Override
            public void onGeolocationPermissionsShowPrompt(String origen, GeolocationPermissions.Callback llamada) {
                if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                    llamada.invoke(origen, true, false);
                } else {
                    origenUbicacion = origen;
                    pedidoUbicacion = llamada;
                    requestPermissions(new String[] {Manifest.permission.ACCESS_FINE_LOCATION}, PERMISO_UBICACION);
                }
            }

            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> llamada, FileChooserParams parametros) {
                if (selectorArchivo != null) {
                    selectorArchivo.onReceiveValue(null);
                }
                selectorArchivo = llamada;
                try {
                    startActivityForResult(parametros.createIntent(), ARCHIVO);
                } catch (RuntimeException e) {
                    selectorArchivo = null;
                    return false;
                }
                return true;
            }
        });
        vista.addJavascriptInterface(new Puente(), "EurekaNative");
        setContentView(vista);
        vista.loadUrl("https://appassets.androidplatform.net/assets/web/mashup.html?seccion=" + seccion);
    }

    @Override
    public void onRequestPermissionsResult(int codigo, String[] permisos, int[] resultados) {
        boolean concedido = resultados.length > 0 && resultados[0] == PackageManager.PERMISSION_GRANTED;
        if (codigo == PERMISO_CAMARA && pedidoCamara != null) {
            if (concedido) {
                pedidoCamara.grant(pedidoCamara.getResources());
            } else {
                pedidoCamara.deny();
            }
            pedidoCamara = null;
        } else if (codigo == PERMISO_UBICACION && pedidoUbicacion != null) {
            pedidoUbicacion.invoke(origenUbicacion, concedido, false);
            pedidoUbicacion = null;
        }
    }

    @Override
    protected void onActivityResult(int codigo, int resultado, Intent datos) {
        if (codigo == ARCHIVO && selectorArchivo != null) {
            selectorArchivo.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(resultado, datos));
            selectorArchivo = null;
        }
    }

    @Override
    protected void onDestroy() {
        if (vista != null) {
            vista.destroy();
        }
        super.onDestroy();
    }
}

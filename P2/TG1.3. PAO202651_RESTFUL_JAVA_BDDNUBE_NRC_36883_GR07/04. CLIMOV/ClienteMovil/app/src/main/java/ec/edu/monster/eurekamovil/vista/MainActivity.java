package ec.edu.monster.eurekamovil.vista;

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
import ec.edu.monster.eurekamovil.controlador.ApiLocal;
import ec.edu.monster.eurekamovil.modelo.RestClient;

/**
 * Unica pantalla: un WebView con la MISMA interfaz web de EurekaBank (login con foto de Monster, menu, cuentas,
 * movimientos, operar y el mashup: conversion de moneda, pago con QR y agencias en mapa). Las llamadas a la API REST salen
 * por el puente EurekaNative. La interfaz se sirve desde https://appassets.androidplatform.net para que el WebView la
 * considere un sitio seguro (necesario para usar la camara y la ubicacion).
 */
public class MainActivity extends Activity {

    private static final String INICIO = "https://appassets.androidplatform.net/assets/web/index.html?nativo=1";
    private static final int PERMISO_CAMARA = 11;
    private static final int PERMISO_UBICACION = 12;
    private static final int ARCHIVO = 13;

    private WebView vista;
    private final ApiLocal api = new ApiLocal();
    private PermissionRequest pedidoCamara;
    private GeolocationPermissions.Callback pedidoUbicacion;
    private String origenUbicacion;
    private ValueCallback<Uri[]> selectorArchivo;

    public class Puente {
        @JavascriptInterface
        public String urlPorDefecto() {
            return RestClient.URL_POR_DEFECTO;
        }

        @JavascriptInterface
        public void llamar(final String id, final String metodo, final String ruta, final String cuerpo) {
            Thread t = new Thread(() -> {
                ApiLocal.Respuesta r = api.atender(metodo, ruta, cuerpo);
                final String js = "window.__eurekaResp('" + id + "'," + r.estado + "," + literal(r.json) + ")";
                vista.post(() -> vista.evaluateJavascript(js, null));
            }, "api-eureka");
            t.setDaemon(true);
            t.start();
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
        vista = new WebView(this);
        vista.setBackgroundColor(Color.parseColor("#F3F6FB"));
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
        vista.loadUrl(INICIO);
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
    public void onBackPressed() {
        if (vista.canGoBack()) {
            vista.goBack();
        } else {
            super.onBackPressed();
        }
    }
}

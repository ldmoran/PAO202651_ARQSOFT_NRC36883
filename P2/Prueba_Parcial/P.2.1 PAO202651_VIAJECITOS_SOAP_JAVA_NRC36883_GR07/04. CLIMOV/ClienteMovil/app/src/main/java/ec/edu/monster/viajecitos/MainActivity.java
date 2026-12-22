package ec.edu.monster.viajecitos;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.os.Bundle;
import android.webkit.GeolocationPermissions;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import androidx.webkit.WebViewAssetLoader;

/** Cliente movil: la interfaz de Viajecitos en un WebView; las llamadas SOAP las hace Java (Puente/SoapClient). */
public class MainActivity extends Activity {
    private WebView vista;
    private ValueCallback<Uri[]> archivo;
    private PermissionRequest camara;

    public class Android {
        @JavascriptInterface
        public void llamar(String id, String servidor, String operacion, String json) {
            new Thread(() -> {
                String respuesta = Puente.atender(servidor, operacion, json);
                vista.post(() -> vista.evaluateJavascript(
                        "window.__resp(" + Json.escribir(id) + "," + Json.escribir(respuesta) + ")", null));
            }).start();
        }
    }

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        vista = new WebView(this);
        WebSettings s = vista.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setGeolocationEnabled(true);
        WebViewAssetLoader cargador = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this)).build();
        vista.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest pedido) {
                return cargador.shouldInterceptRequest(pedido.getUrl());
            }
        });
        vista.setWebChromeClient(new WebChromeClient() {
            /* camara para leer el QR: la pagina la pide y aqui se pide el permiso de Android */
            @Override
            public void onPermissionRequest(PermissionRequest pedido) {
                runOnUiThread(() -> {
                    if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) pedido.grant(pedido.getResources());
                    else {
                        camara = pedido;
                        requestPermissions(new String[]{Manifest.permission.CAMERA}, 2);
                    }
                });
            }

            /* "Subir foto del QR" */
            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> respuesta, FileChooserParams parametros) {
                if (archivo != null) archivo.onReceiveValue(null);
                archivo = respuesta;
                startActivityForResult(parametros.createIntent(), 3);
                return true;
            }

            @Override
            public void onGeolocationPermissionsShowPrompt(String origen, GeolocationPermissions.Callback respuesta) {
                boolean permitido = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
                if (!permitido) requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION}, 1);
                respuesta.invoke(origen, permitido, false);
            }
        });
        vista.addJavascriptInterface(new Android(), "Android");
        setContentView(vista);
        vista.loadUrl("https://appassets.androidplatform.net/assets/web/index.html?canal=movil");
    }

    @Override
    public void onRequestPermissionsResult(int codigo, String[] permisos, int[] resultados) {
        if (codigo != 2 || camara == null) return;
        if (resultados.length > 0 && resultados[0] == PackageManager.PERMISSION_GRANTED) camara.grant(camara.getResources());
        else camara.deny();
        camara = null;
    }

    @Override
    protected void onActivityResult(int codigo, int resultado, Intent datos) {
        if (codigo != 3 || archivo == null) return;
        archivo.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(resultado, datos));
        archivo = null;
    }
}

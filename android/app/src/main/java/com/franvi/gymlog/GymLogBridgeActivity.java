package com.franvi.gymlog;

import android.os.Build;
import android.os.Bundle;
import android.webkit.WebSettings;
import android.webkit.WebView;

import com.getcapacitor.BridgeActivity;
import com.getcapacitor.Bridge;

/**
 * BridgeActivity personalizada que desactiva Force Dark INMEDIATAMENTE
 * después de crear el WebView, ANTES de que se cargue cualquier contenido.
 * 
 * Extiende la BridgeActivity de Capacitor y desactiva Force Dark
 * en el WebView inmediatamente después de su creación.
 */
public class GymLogBridgeActivity extends BridgeActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // Desactivar Force Dark ANTES de super.onCreate() para que afecte al WebView
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                java.lang.reflect.Method method = WebView.class.getDeclaredMethod("setForceDark", int.class);
                method.setAccessible(true);
                method.invoke(null, WebSettings.FORCE_DARK_OFF);
            } catch (Exception ignored) { }
        }
        
        super.onCreate(savedInstanceState);
        
        // Refuerzo adicional: desactivar en el WebView creado por super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                Bridge bridge = getBridge();
                if (bridge != null) {
                    WebView webView = bridge.getWebView();
                    if (webView != null) {
                        webView.getSettings().setForceDark(WebSettings.FORCE_DARK_OFF);
                    }
                }
            } catch (Exception ignored) { }
        }
    }
}